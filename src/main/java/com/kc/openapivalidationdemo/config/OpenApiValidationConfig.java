package com.kc.openapivalidationdemo.config;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Dynamically registers one OpenApiValidationInterceptorWrapper per spec entry in
 * application.yaml. No customer/payment paths are hardcoded here — everything comes
 * from OpenApiValidationProperties.
 */
@Configuration
public class OpenApiValidationConfig implements WebMvcConfigurer {

    private final OpenApiValidationProperties properties;
    private final ResourceLoader resourceLoader;

    public OpenApiValidationConfig(OpenApiValidationProperties properties,
                                   ResourceLoader resourceLoader) {
        this.properties = properties;
        this.resourceLoader = resourceLoader;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        for (OpenApiValidationProperties.SpecConfig spec : properties.getSpecs()) {
            OpenApiInteractionValidator validator = buildValidator(spec.getSpecLocation());
            registry.addInterceptor(new OpenApiValidationInterceptorWrapper(validator))
                    .addPathPatterns(spec.getPathPattern())
                    // Never validate the metadata endpoint against an API spec
                    .excludePathPatterns("/api/validation-metadata/**");
        }
    }

    private OpenApiInteractionValidator buildValidator(String specLocation) {
        try {
            Resource resource = resourceLoader.getResource(specLocation);
            String specContent = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return OpenApiInteractionValidator
                    .createForInlineApiSpecification(specContent)
                    .build();
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to load OpenAPI spec from: " + specLocation, e);
        }
    }
}
