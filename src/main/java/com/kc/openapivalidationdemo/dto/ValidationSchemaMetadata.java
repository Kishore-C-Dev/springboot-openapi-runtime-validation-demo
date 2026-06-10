package com.kc.openapivalidationdemo.dto;

import java.util.List;
import java.util.Map;

public class ValidationSchemaMetadata {

    private String apiName;
    private String schemaName;
    private List<String> required;
    private Map<String, ValidationFieldMetadata> fields;

    public ValidationSchemaMetadata() {}

    public String getApiName() { return apiName; }
    public void setApiName(String apiName) { this.apiName = apiName; }

    public String getSchemaName() { return schemaName; }
    public void setSchemaName(String schemaName) { this.schemaName = schemaName; }

    public List<String> getRequired() { return required; }
    public void setRequired(List<String> required) { this.required = required; }

    public Map<String, ValidationFieldMetadata> getFields() { return fields; }
    public void setFields(Map<String, ValidationFieldMetadata> fields) { this.fields = fields; }
}
