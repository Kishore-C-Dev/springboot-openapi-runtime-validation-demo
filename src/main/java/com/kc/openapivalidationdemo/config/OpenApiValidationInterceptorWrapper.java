package com.kc.openapivalidationdemo.config;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.report.ValidationReport;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;

/**
 * HandlerInterceptor that validates incoming requests against an OpenAPI spec using
 * Atlassian's OpenApiInteractionValidator. Throws OpenApiValidationException on failure
 * so ApiValidationExceptionHandler can return a structured 400 response.
 *
 * Request body is readable here because RequestBodyCachingFilter has already wrapped
 * the request in a CachedBodyHttpServletRequest.
 */
public class OpenApiValidationInterceptorWrapper implements HandlerInterceptor {

    private final OpenApiInteractionValidator validator;

    public OpenApiValidationInterceptorWrapper(OpenApiInteractionValidator validator) {
        this.validator = validator;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                              HttpServletResponse response,
                              Object handler) throws IOException {

        String method = request.getMethod();
        String path = request.getRequestURI();

        SimpleRequest.Builder builder = new SimpleRequest.Builder(method, path);

        // Forward all request headers to the validator
        Enumeration<String> headerNames = request.getHeaderNames();
        if (headerNames != null) {
            for (String name : Collections.list(headerNames)) {
                builder.withHeader(name, Collections.list(request.getHeaders(name)));
            }
        }

        // Forward query parameters
        request.getParameterMap().forEach((name, values) -> {
            for (String value : values) {
                builder.withQueryParam(name, value);
            }
        });

        // Read body — re-readable because RequestBodyCachingFilter has cached it
        byte[] bodyBytes = request.getInputStream().readAllBytes();
        if (bodyBytes.length > 0) {
            builder.withBody(new String(bodyBytes, StandardCharsets.UTF_8));
        }

        SimpleRequest simpleRequest = builder.build();
        ValidationReport report = validator.validateRequest(simpleRequest);

        if (report.hasErrors()) {
            throw new OpenApiValidationException(report);
        }

        return true;
    }
}
