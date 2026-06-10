package com.kc.openapivalidationdemo.dto;

public record FieldErrorResponse(
        String field,
        String message
) {}
