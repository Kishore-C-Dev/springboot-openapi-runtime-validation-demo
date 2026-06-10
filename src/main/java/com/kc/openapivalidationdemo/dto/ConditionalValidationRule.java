package com.kc.openapivalidationdemo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConditionalValidationRule {

    private Map<String, Object> when;
    private String pattern;
    private Integer maxLength;
    private String message;

    public ConditionalValidationRule() {}

    public Map<String, Object> getWhen() { return when; }
    public void setWhen(Map<String, Object> when) { this.when = when; }

    public String getPattern() { return pattern; }
    public void setPattern(String pattern) { this.pattern = pattern; }

    public Integer getMaxLength() { return maxLength; }
    public void setMaxLength(Integer maxLength) { this.maxLength = maxLength; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
