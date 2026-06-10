package com.kc.openapivalidationdemo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ValidationFieldMetadata {

    private String type;
    private Boolean required;
    private Integer minLength;
    private Integer maxLength;
    private String pattern;
    private List<String> enumValues;
    private Double minimum;
    private Double maximum;
    private Integer minItems;
    private Integer maxItems;
    private String format;
    private Boolean additionalProperties;
    private String label;
    private String message;
    private Integer order;
    private List<ConditionalValidationRule> conditionalRules;

    public ValidationFieldMetadata() {}

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Boolean getRequired() { return required; }
    public void setRequired(Boolean required) { this.required = required; }

    public Integer getMinLength() { return minLength; }
    public void setMinLength(Integer minLength) { this.minLength = minLength; }

    public Integer getMaxLength() { return maxLength; }
    public void setMaxLength(Integer maxLength) { this.maxLength = maxLength; }

    public String getPattern() { return pattern; }
    public void setPattern(String pattern) { this.pattern = pattern; }

    public List<String> getEnumValues() { return enumValues; }
    public void setEnumValues(List<String> enumValues) { this.enumValues = enumValues; }

    public Double getMinimum() { return minimum; }
    public void setMinimum(Double minimum) { this.minimum = minimum; }

    public Double getMaximum() { return maximum; }
    public void setMaximum(Double maximum) { this.maximum = maximum; }

    public Integer getMinItems() { return minItems; }
    public void setMinItems(Integer minItems) { this.minItems = minItems; }

    public Integer getMaxItems() { return maxItems; }
    public void setMaxItems(Integer maxItems) { this.maxItems = maxItems; }

    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }

    public Boolean getAdditionalProperties() { return additionalProperties; }
    public void setAdditionalProperties(Boolean additionalProperties) {
        this.additionalProperties = additionalProperties;
    }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Integer getOrder() { return order; }
    public void setOrder(Integer order) { this.order = order; }

    public List<ConditionalValidationRule> getConditionalRules() { return conditionalRules; }
    public void setConditionalRules(List<ConditionalValidationRule> conditionalRules) {
        this.conditionalRules = conditionalRules;
    }
}
