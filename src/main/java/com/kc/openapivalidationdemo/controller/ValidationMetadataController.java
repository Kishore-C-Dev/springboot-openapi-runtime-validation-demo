package com.kc.openapivalidationdemo.controller;

import com.kc.openapivalidationdemo.dto.ValidationSchemaMetadata;
import com.kc.openapivalidationdemo.service.ValidationMetadataService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes OpenAPI-derived validation metadata so React/UI components can apply
 * the same field-level rules (required, maxLength, regex, enum) without hardcoding them.
 */
@RestController
@RequestMapping("/api/validation-metadata")
public class ValidationMetadataController {

    private final ValidationMetadataService metadataService;

    public ValidationMetadataController(ValidationMetadataService metadataService) {
        this.metadataService = metadataService;
    }

    @GetMapping("/{apiName}/{schemaName}")
    public ResponseEntity<ValidationSchemaMetadata> getMetadata(
            @PathVariable String apiName,
            @PathVariable String schemaName) {

        return metadataService.getMetadata(apiName, schemaName)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
