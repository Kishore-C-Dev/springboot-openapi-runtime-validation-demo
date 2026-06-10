package com.kc.openapivalidationdemo.dto;

import java.util.List;

public record ErrorResponse(
        String code,
        String message,
        List<FieldErrorResponse> errors
) {}
