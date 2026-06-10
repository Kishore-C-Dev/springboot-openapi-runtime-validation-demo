package com.kc.openapivalidationdemo.service;

import com.kc.openapivalidationdemo.config.OpenApiValidationProperties;
import com.kc.openapivalidationdemo.dto.ConditionalValidationRule;
import com.kc.openapivalidationdemo.dto.ValidationFieldMetadata;
import com.kc.openapivalidationdemo.dto.ValidationSchemaMetadata;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Stream;
import java.util.stream.Collectors;

/**
 * Parses OpenAPI YAML specs (via SnakeYAML) and exposes flattened field-level
 * validation metadata so UI components can apply the same rules client-side.
 *
 * Key behaviours:
 *  - Resolves $ref references within the same spec
 *  - Recurses into nested objects using dot-notation paths (e.g. address.city)
 *  - Emits array item metadata with a [] suffix (e.g. tags[])
 *  - Handles oneOf by merging common fields and producing conditionalRules for
 *    fields that differ across variants (e.g. address.postalCode for US vs international)
 */
@Service
public class ValidationMetadataService {

    private final Map<String, String> apiSpecMap;        // apiName → specLocation
    private final ResourceLoader resourceLoader;
    private final Map<String, Map<String, Object>> specCache = new HashMap<>();

    public ValidationMetadataService(OpenApiValidationProperties properties,
                                     ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
        this.apiSpecMap = properties.getSpecs().stream()
                .collect(Collectors.toMap(
                        OpenApiValidationProperties.SpecConfig::getApiName,
                        OpenApiValidationProperties.SpecConfig::getSpecLocation
                ));
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    public Optional<ValidationSchemaMetadata> getMetadata(String apiName, String schemaName) {
        if (!apiSpecMap.containsKey(apiName)) {
            return Optional.empty();
        }

        Map<String, Object> spec = loadSpec(apiName);
        Map<String, Object> schemas = getSchemas(spec);

        if (!schemas.containsKey(schemaName)) {
            return Optional.empty();
        }

        Map<String, Object> schema = castMap(schemas.get(schemaName));
        List<String> required = getStringList(schema, "required");

        Map<String, ValidationFieldMetadata> fields = new LinkedHashMap<>();
        processSchema(schema, "", required, fields, spec);

        ValidationSchemaMetadata result = new ValidationSchemaMetadata();
        result.setApiName(apiName);
        result.setSchemaName(schemaName);
        result.setRequired(required);
        result.setFields(fields);
        return Optional.of(result);
    }

    // -------------------------------------------------------------------------
    // Schema traversal
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private void processSchema(Map<String, Object> schema,
                                String prefix,
                                List<String> parentRequired,
                                Map<String, ValidationFieldMetadata> output,
                                Map<String, Object> spec) {

        Map<String, Object> properties = castMap(schema.get("properties"));
        if (properties == null) return;

        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            String fieldName = entry.getKey();
            String fieldPath = prefix.isEmpty() ? fieldName : prefix + "." + fieldName;
            Map<String, Object> fieldSchema = resolveIfRef(castMap(entry.getValue()), spec);
            if (fieldSchema == null) continue;

            boolean isRequired = parentRequired.contains(fieldName);

            // oneOf at the property level (e.g. address)
            if (fieldSchema.containsKey("oneOf")) {
                processOneOf(fieldPath, fieldSchema, isRequired, output, spec);
                continue;
            }

            String type = (String) fieldSchema.get("type");

            if ("object".equals(type) || fieldSchema.containsKey("properties")) {
                // Recurse into nested object — don't emit the parent field itself
                List<String> nestedRequired = getStringList(fieldSchema, "required");
                processSchema(fieldSchema, fieldPath, nestedRequired, output, spec);
                continue;
            }

            if ("array".equals(type)) {
                processArray(fieldPath, fieldSchema, isRequired, output, spec);
                continue;
            }

            // Leaf field
            ValidationFieldMetadata meta = buildFieldMeta(fieldSchema, isRequired);
            output.put(fieldPath, meta);
        }
    }

    private void processArray(String fieldPath,
                               Map<String, Object> fieldSchema,
                               boolean isRequired,
                               Map<String, ValidationFieldMetadata> output,
                               Map<String, Object> spec) {
        // Emit the array-level metadata
        ValidationFieldMetadata arrayMeta = buildFieldMeta(fieldSchema, isRequired);
        arrayMeta.setType("array");
        output.put(fieldPath, arrayMeta);

        // Emit item-level metadata
        Map<String, Object> items = resolveIfRef(castMap(fieldSchema.get("items")), spec);
        if (items != null) {
            String itemPath = fieldPath + "[]";
            String itemType = (String) items.get("type");
            if ("object".equals(itemType) || items.containsKey("properties")) {
                List<String> nestedRequired = getStringList(items, "required");
                processSchema(items, itemPath, nestedRequired, output, spec);
            } else {
                ValidationFieldMetadata itemMeta = buildFieldMeta(items, false);
                output.put(itemPath, itemMeta);
            }
        }
    }

    /**
     * Handles a property that contains oneOf (e.g. address: oneOf [USAddress, InternationalAddress]).
     *
     * Strategy:
     * 1. Collect all variants and resolve their schemas.
     * 2. Identify the discriminating field (one where each variant has a single-value enum).
     * 3. For fields common to all variants with the same constraints → emit once, marked required
     *    if required in any variant.
     * 4. For fields that differ across variants → emit with conditionalRules.
     */
    @SuppressWarnings("unchecked")
    private void processOneOf(String prefix,
                               Map<String, Object> containerSchema,
                               boolean parentIsRequired,
                               Map<String, ValidationFieldMetadata> output,
                               Map<String, Object> spec) {

        List<Object> oneOfList = (List<Object>) containerSchema.get("oneOf");
        List<Map<String, Object>> variants = new ArrayList<>();

        for (Object item : oneOfList) {
            Map<String, Object> resolved = resolveIfRef(castMap(item), spec);
            if (resolved != null) variants.add(resolved);
        }

        if (variants.isEmpty()) return;

        // Find the discriminating field in each variant
        // It's the field whose enum list has exactly one value in each variant (or differs)
        String discriminatorField = findDiscriminatorField(variants);

        // Collect all field names across variants
        Set<String> allFieldNames = new LinkedHashSet<>();
        for (Map<String, Object> variant : variants) {
            Map<String, Object> props = castMap(variant.get("properties"));
            if (props != null) allFieldNames.addAll(props.keySet());
        }

        for (String fieldName : allFieldNames) {
            String fieldPath = prefix.isEmpty() ? fieldName : prefix + "." + fieldName;

            List<FieldVariantInfo> variantInfos = new ArrayList<>();
            for (Map<String, Object> variant : variants) {
                List<String> variantRequired = getStringList(variant, "required");
                Map<String, Object> props = castMap(variant.get("properties"));
                if (props == null || !props.containsKey(fieldName)) continue;

                Map<String, Object> fieldSchema = resolveIfRef(castMap(props.get(fieldName)), spec);
                if (fieldSchema == null) continue;

                boolean isRequired = variantRequired.contains(fieldName);

                // Get the discriminating value for this variant
                String discriminatingValue = null;
                if (discriminatorField != null) {
                    Map<String, Object> discProps = castMap(variant.get("properties"));
                    if (discProps != null && discProps.containsKey(discriminatorField)) {
                        Map<String, Object> discSchema = castMap(discProps.get(discriminatorField));
                        List<String> enumVals = getStringList(discSchema, "enum");
                        if (enumVals.size() == 1) {
                            discriminatingValue = enumVals.get(0);
                        }
                    }
                }

                variantInfos.add(new FieldVariantInfo(fieldSchema, isRequired, discriminatingValue));
            }

            if (variantInfos.isEmpty()) continue;

            // Check if all variants have the same constraints for this field
            if (allSameConstraints(variantInfos)) {
                boolean isRequired = variantInfos.stream().anyMatch(v -> v.required);
                ValidationFieldMetadata meta = buildFieldMeta(variantInfos.get(0).schema, isRequired);
                output.put(fieldPath, meta);
            } else {
                // Fields differ — emit with conditional rules
                ValidationFieldMetadata meta = buildConditionalMeta(
                        fieldPath, fieldName, variantInfos, discriminatorField, prefix, parentIsRequired);
                output.put(fieldPath, meta);
            }
        }
    }

    private ValidationFieldMetadata buildConditionalMeta(
            String fieldPath,
            String fieldName,
            List<FieldVariantInfo> variantInfos,
            String discriminatorField,
            String prefix,
            boolean parentIsRequired) {

        ValidationFieldMetadata meta = new ValidationFieldMetadata();
        meta.setType("string");
        meta.setRequired(variantInfos.stream().anyMatch(v -> v.required));

        // Pick label/message from the first variant's schema
        meta.setLabel((String) variantInfos.get(0).schema.get("x-ui-label"));
        meta.setMessage((String) variantInfos.get(0).schema.get("x-ui-message"));

        List<ConditionalValidationRule> rules = new ArrayList<>();

        String discFieldPath = prefix.isEmpty()
                ? discriminatorField
                : prefix + "." + discriminatorField;

        for (FieldVariantInfo info : variantInfos) {
            ConditionalValidationRule rule = new ConditionalValidationRule();

            Map<String, Object> when = new LinkedHashMap<>();
            when.put("field", discFieldPath);
            if (info.discriminatingValue != null) {
                when.put("equals", info.discriminatingValue);
            }
            rule.setWhen(when);

            // Populate rule constraints from this variant's schema
            Object patternVal = info.schema.get("pattern");
            if (patternVal != null) rule.setPattern(patternVal.toString());

            Object maxLenVal = info.schema.get("maxLength");
            if (maxLenVal != null) rule.setMaxLength(toInteger(maxLenVal));

            String ruleMessage = (String) info.schema.get("x-ui-message");
            rule.setMessage(ruleMessage);

            rules.add(rule);
        }

        meta.setConditionalRules(rules);
        return meta;
    }

    // -------------------------------------------------------------------------
    // Metadata builders
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private ValidationFieldMetadata buildFieldMeta(Map<String, Object> schema, boolean isRequired) {
        ValidationFieldMetadata meta = new ValidationFieldMetadata();
        meta.setRequired(isRequired);

        Object typeVal = schema.get("type");
        if (typeVal != null) meta.setType(typeVal.toString());

        Object minLen = schema.get("minLength");
        if (minLen != null) meta.setMinLength(toInteger(minLen));

        Object maxLen = schema.get("maxLength");
        if (maxLen != null) meta.setMaxLength(toInteger(maxLen));

        Object pattern = schema.get("pattern");
        if (pattern != null) meta.setPattern(pattern.toString());

        List<Object> enumRaw = (List<Object>) schema.get("enum");
        if (enumRaw != null) {
            meta.setEnumValues(enumRaw.stream().map(Object::toString).collect(Collectors.toList()));
        }

        Object minimum = schema.get("minimum");
        if (minimum != null) meta.setMinimum(toDouble(minimum));

        Object maximum = schema.get("maximum");
        if (maximum != null) meta.setMaximum(toDouble(maximum));

        Object minItems = schema.get("minItems");
        if (minItems != null) meta.setMinItems(toInteger(minItems));

        Object maxItems = schema.get("maxItems");
        if (maxItems != null) meta.setMaxItems(toInteger(maxItems));

        Object format = schema.get("format");
        if (format != null) meta.setFormat(format.toString());

        Object addlProps = schema.get("additionalProperties");
        if (addlProps instanceof Boolean b) meta.setAdditionalProperties(b);

        meta.setLabel((String) schema.get("x-ui-label"));
        meta.setMessage((String) schema.get("x-ui-message"));

        Object order = schema.get("x-ui-order");
        if (order != null) meta.setOrder(toInteger(order));

        return meta;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadSpec(String apiName) {
        return specCache.computeIfAbsent(apiName, name -> {
            String location = apiSpecMap.get(name);
            Resource resource = resourceLoader.getResource(location);
            try (InputStream is = resource.getInputStream()) {
                return (Map<String, Object>) new Yaml().load(is);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load spec for apiName=" + name, e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getSchemas(Map<String, Object> spec) {
        Map<String, Object> components = castMap(spec.get("components"));
        if (components == null) return Map.of();
        Map<String, Object> schemas = castMap(components.get("schemas"));
        return schemas != null ? schemas : Map.of();
    }

    /** Resolves a $ref if present, otherwise returns the schema as-is. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> resolveIfRef(Map<String, Object> schema,
                                              Map<String, Object> spec) {
        if (schema == null) return null;
        String ref = (String) schema.get("$ref");
        if (ref == null) return schema;

        // ref format: "#/components/schemas/MySchema"
        String[] parts = ref.replace("#/", "").split("/");
        Object current = spec;
        for (String part : parts) {
            if (!(current instanceof Map)) return null;
            current = ((Map<String, Object>) current).get(part);
        }
        return castMap(current);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Object obj) {
        if (obj instanceof Map) return (Map<String, Object>) obj;
        return null;
    }

    @SuppressWarnings("unchecked")
    private List<String> getStringList(Map<String, Object> schema, String key) {
        if (schema == null) return List.of();
        Object val = schema.get(key);
        if (val instanceof List<?> list) {
            return list.stream().map(Object::toString).collect(Collectors.toList());
        }
        return List.of();
    }

    private Integer toInteger(Object val) {
        if (val instanceof Integer i) return i;
        if (val instanceof Number n) return n.intValue();
        return null;
    }

    private Double toDouble(Object val) {
        if (val instanceof Double d) return d;
        if (val instanceof Number n) return n.doubleValue();
        return null;
    }

    /**
     * Returns the field name that discriminates between oneOf variants.
     *
     * A field qualifies when:
     * - every variant has a non-empty enum for that field, AND
     * - the enum sets across variants are mutually exclusive (no shared values), AND
     * - at least one variant has a single-value enum (used as the `equals` condition)
     *
     * Example: USAddress has countryCode: [US], InternationalAddress has [CA,IN,GB,OTHER].
     * The sets are disjoint and one is a singleton → "countryCode" is the discriminator.
     */
    private String findDiscriminatorField(List<Map<String, Object>> variants) {
        if (variants.isEmpty()) return null;

        Map<String, Object> firstProps = castMap(variants.get(0).get("properties"));
        if (firstProps == null) return null;

        for (String candidateField : firstProps.keySet()) {
            List<Set<String>> enumSets = new ArrayList<>();
            boolean valid = true;

            for (Map<String, Object> variant : variants) {
                Map<String, Object> props = castMap(variant.get("properties"));
                if (props == null || !props.containsKey(candidateField)) { valid = false; break; }
                List<String> enumVals = getStringList(castMap(props.get(candidateField)), "enum");
                if (enumVals.isEmpty()) { valid = false; break; }
                enumSets.add(new HashSet<>(enumVals));
            }
            if (!valid) continue;

            // Check mutual exclusivity
            boolean disjoint = true;
            for (int i = 0; i < enumSets.size() && disjoint; i++) {
                for (int j = i + 1; j < enumSets.size() && disjoint; j++) {
                    Set<String> intersection = new HashSet<>(enumSets.get(i));
                    intersection.retainAll(enumSets.get(j));
                    if (!intersection.isEmpty()) disjoint = false;
                }
            }
            if (!disjoint) continue;

            // At least one variant must have a single-value enum (usable as equals condition)
            boolean hasSingleton = enumSets.stream().anyMatch(s -> s.size() == 1);
            if (hasSingleton) return candidateField;
        }
        return null;
    }

    /** Returns true if all variants have identical constraints for a given field. */
    private boolean allSameConstraints(List<FieldVariantInfo> infos) {
        if (infos.size() <= 1) return true;
        FieldVariantInfo first = infos.get(0);
        for (int i = 1; i < infos.size(); i++) {
            if (!schemasEquivalent(first.schema, infos.get(i).schema)) return false;
        }
        return true;
    }

    private boolean schemasEquivalent(Map<String, Object> a, Map<String, Object> b) {
        // Compare the validation-relevant keys only
        List<String> keys = List.of("type", "minLength", "maxLength", "pattern", "enum",
                "minimum", "maximum", "minItems", "maxItems");
        for (String key : keys) {
            if (!Objects.equals(a.get(key), b.get(key))) return false;
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // Inner helper record
    // -------------------------------------------------------------------------

    private record FieldVariantInfo(
            Map<String, Object> schema,
            boolean required,
            String discriminatingValue
    ) {}
}
