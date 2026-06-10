package com.kc.openapivalidationdemo.config;

import com.atlassian.oai.validator.report.ValidationReport;
import com.kc.openapivalidationdemo.dto.ErrorResponse;
import com.kc.openapivalidationdemo.dto.FieldErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Converts OpenApiValidationException (thrown by the interceptor) into a structured
 * 400 response. Also catches unhandled exceptions and returns a clean 500.
 */
@RestControllerAdvice
public class ApiValidationExceptionHandler {

    @ExceptionHandler(OpenApiValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleOpenApiValidation(OpenApiValidationException ex) {
        List<FieldErrorResponse> errors = ex.getValidationReport().getMessages().stream()
                .filter(msg -> msg.getLevel() == ValidationReport.Level.ERROR)
                .flatMap(msg -> expandMessage(msg).stream())
                .map(this::toFieldError)
                .distinct()
                .collect(Collectors.toList());

        return new ErrorResponse("VALIDATION_FAILED", "Request validation failed", errors);
    }

    /**
     * For oneOf failures, the top-level message is generic ("matched 0 out of 2").
     * The actual field-level errors live in nested messages. We prefer those when they
     * have a more specific field path than the parent.
     */
    private List<ValidationReport.Message> expandMessage(ValidationReport.Message message) {
        List<ValidationReport.Message> nested = message.getNestedMessages();
        if (nested == null || nested.isEmpty()) {
            return List.of(message);
        }
        // Collect leaf messages that have specific field paths
        List<ValidationReport.Message> leaves = nested.stream()
                .filter(m -> m.getLevel() == ValidationReport.Level.ERROR)
                .flatMap(m -> expandMessage(m).stream())
                .collect(Collectors.toList());

        if (!leaves.isEmpty()) {
            return leaves;
        }
        return List.of(message);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleGenericException(Exception ex) {
        return new ErrorResponse("INTERNAL_SERVER_ERROR", "Mock server error occurred", List.of());
    }

    // -------------------------------------------------------------------------

    private FieldErrorResponse toFieldError(ValidationReport.Message message) {
        String field = extractFieldPath(message);
        String humanMessage = buildHumanMessage(message, field);
        return new FieldErrorResponse(field, humanMessage);
    }

    private String extractFieldPath(ValidationReport.Message message) {
        // Prefer the JSON Pointer from the validation context
        // Pointers.getInstance() returns the JSON pointer into the request body,
        // e.g. "/address/postalCode". Convert to dot notation "address.postalCode".
        // A pointer of just "/" means the root object — we treat that as no useful path.
        Optional<String> pointerPath = message.getContext()
                .flatMap(ctx -> ctx.getPointers())
                .map(p -> p.getInstance())
                .filter(s -> s != null && !s.isBlank() && !s.equals("/"))
                .map(raw -> raw.replaceFirst("^/", "").replace("/", "."))
                .filter(s -> !s.isBlank());

        if (pointerPath.isPresent()) {
            return pointerPath.get();
        }

        // Fall back: extract field name from raw message text where possible
        String raw = message.getMessage();
        if (raw.contains("missing required properties")) {
            // e.g. Object has missing required properties (["lastName"])
            Matcher m = Pattern.compile("\\[\"([^\"]+)\"").matcher(raw);
            if (m.find()) {
                return m.group(1);
            }
        }
        if (raw.contains("not allowed by the schema")) {
            // e.g. Object instance has properties which are not allowed by the schema: ["unknownField"]
            Matcher m = Pattern.compile("\\[\"([^\"]+)\"").matcher(raw);
            if (m.find()) {
                return m.group(1);
            }
        }
        return "request";
    }

    private String buildHumanMessage(ValidationReport.Message message, String fieldPath) {
        String raw = message.getMessage();

        // Pattern / regex failure
        if (raw.contains("does not match") || raw.contains("regex") || raw.contains("not match")) {
            if (fieldPath.contains("postalCode") || raw.contains("\\d{5}")) {
                return "Invalid zip code. US zip code must be 5 digits, 5+4 format, or 9 digits.";
            }
            return "Value does not match the required format.";
        }

        // Enum failure
        if (raw.contains("not found in enum") || raw.contains("not one of the allowed values")) {
            String enumPart = extractEnumValues(raw);
            return "Invalid value. Allowed values are: " + enumPart + ".";
        }

        // Missing required
        if (raw.contains("missing required") || raw.contains("required property")) {
            return "Required field is missing.";
        }

        // Max length
        if (raw.contains("too long") || raw.contains("maxLength")) {
            return "Value exceeds maximum allowed length.";
        }

        // Min length
        if (raw.contains("too short") || raw.contains("minLength")) {
            return "Value is shorter than the minimum required length.";
        }

        // Additional properties
        if (raw.contains("not allowed by the schema") || raw.contains("additionalProperties")) {
            return "Unknown field is not allowed.";
        }

        // Minimum / maximum (numeric)
        if (raw.contains("minimum") || raw.contains("maximum")) {
            return "Value is outside the allowed numeric range.";
        }

        // oneOf failure — neither variant matched
        if (raw.contains("oneOf") || raw.contains("One of")) {
            return "Request does not match any of the allowed schemas. Check required fields and formats.";
        }

        return raw;
    }

    private String extractEnumValues(String raw) {
        // Atlassian format: Instance value ("X") not found in enum (possible values: ["A","B","C"])
        // We specifically look for "possible values: [...]" to avoid matching the path bracket.
        Matcher possibleValues = Pattern.compile("possible values:\\s*\\[([^]]+)]").matcher(raw);
        if (possibleValues.find()) {
            return possibleValues.group(1).replace("\"", "").replace(",", ", ");
        }
        // Fallback: find any bracket containing quoted comma-separated values (not "Path '...'")
        Matcher anyBracket = Pattern.compile("\\[\"([^]]+)]").matcher(raw);
        while (anyBracket.find()) {
            String candidate = anyBracket.group(1);
            if (!candidate.startsWith("Path ")) {
                return candidate.replace("\"", "").replace(",", ", ");
            }
        }
        return "see API specification";
    }
}
