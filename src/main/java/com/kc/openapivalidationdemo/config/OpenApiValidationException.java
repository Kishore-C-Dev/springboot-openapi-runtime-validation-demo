package com.kc.openapivalidationdemo.config;

import com.atlassian.oai.validator.report.ValidationReport;

public class OpenApiValidationException extends RuntimeException {

    private final ValidationReport validationReport;

    public OpenApiValidationException(ValidationReport validationReport) {
        super("OpenAPI request validation failed");
        this.validationReport = validationReport;
    }

    public ValidationReport getValidationReport() {
        return validationReport;
    }
}
