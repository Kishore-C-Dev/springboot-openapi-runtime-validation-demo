# Spring Boot Runtime OpenAPI Validation Demo

A complete demonstration of **contract-first API validation** using Spring Boot 3,
Java 17, and the [Atlassian OpenAPI Request Validator](https://bitbucket.org/atlassian/swagger-request-validator).

All validation rules (required fields, max/min length, regex patterns, enums, nested objects,
arrays, and `additionalProperties`) live **only** in OpenAPI YAML specs. No `@NotNull`,
`@Size`, `@Pattern`, or Java enum checks are hardcoded in DTOs or controllers.

A companion `/api/validation-metadata` endpoint lets React/UI components derive the exact
same rules client-side without duplicating them.

---

## What This Repo Demonstrates

| Feature | How it works |
|---|---|
| Runtime schema validation | Atlassian `OpenApiInteractionValidator` runs in a `HandlerInterceptor` before the controller |
| Spec-driven — no DTO annotations | Zero Bean Validation annotations; OpenAPI YAML is the single source of truth |
| Dynamic multi-spec loading | Interceptors registered programmatically from `application.yaml` |
| US zip code validation | Regex `^\d{5}(-?\d{4})?$` enforced by the spec |
| International postal codes | `maxLength: 20`, no regex — spec says so |
| `additionalProperties: false` | Extra JSON fields → instant 400 |
| Nested object & array validation | Fully validated recursively by the spec |
| `oneOf` address schemas | US vs. international address discriminated by `countryCode` enum |
| Vendor extensions `x-ui-*` | `x-ui-label`, `x-ui-message`, `x-ui-order` stored in YAML |
| Validation metadata API | `/api/validation-metadata/{api}/{schema}` returns flattened field rules |

---

## Why OpenAPI Spec-Based Runtime Validation?

Traditional Java APIs duplicate validation logic in two places:

1. Bean Validation annotations (`@NotNull`, `@Pattern`, …) in the DTO
2. The OpenAPI spec for documentation purposes

This creates drift — the spec says one thing, the code enforces another.

**Spec-first runtime validation** keeps a single source of truth. The spec *is* the
validator. When the spec changes, validation changes automatically.

---

## Why No Validation Annotations in DTOs?

Annotations like `@NotNull`, `@Size(max=50)` in a DTO encode the same rule the OpenAPI
spec already encodes. That duplication:

- Requires two places to be kept in sync
- Makes the spec non-authoritative (real enforcement is in Java)
- Prevents the validation metadata API from being the single source of truth for UIs

This project uses `CustomerCreateRequest` and `PaymentCreateRequest` as plain POJOs that
the controller binds the JSON into — the Atlassian interceptor has already rejected anything
invalid before the controller runs.

> **Business validations still belong in Java.** See [Business vs Schema Validation](#business-vs-schema-validation).

---

## Repository Structure

```
src/
  main/
    java/com/example/openapivalidationdemo/
      OpenApiValidationDemoApplication.java
      config/
        OpenApiValidationProperties.java      ← @ConfigurationProperties binding
        OpenApiValidationConfig.java          ← WebMvcConfigurer; registers interceptors
        OpenApiValidationInterceptorWrapper.java ← HandlerInterceptor using Atlassian core
        CachedBodyHttpServletRequest.java     ← caches body so it can be read twice
        RequestBodyCachingFilter.java         ← @Order(HIGHEST_PRECEDENCE) filter
        OpenApiValidationException.java       ← thrown by interceptor on failure
        ApiValidationExceptionHandler.java    ← @RestControllerAdvice → structured 400/500
      controller/
        CustomerController.java
        PaymentController.java
        ValidationMetadataController.java
      dto/
        CustomerCreateRequest.java            ← plain POJO, no annotations
        PaymentCreateRequest.java
        ErrorResponse.java
        FieldErrorResponse.java
        ValidationSchemaMetadata.java
        ValidationFieldMetadata.java
        ConditionalValidationRule.java
      service/
        ValidationMetadataService.java        ← parses YAML, returns metadata
    resources/
      application.yaml
      openapi/
        customer-api.yaml                     ← OpenAPI 3.0.3 spec
        payment-api.yaml
  test/
    java/com/example/openapivalidationdemo/
      CustomerApiValidationTest.java
      PaymentApiValidationTest.java
      ValidationMetadataApiTest.java
```

---

## Architecture Flow

```
HTTP Request
  │
  ▼
RequestBodyCachingFilter          ← reads & caches body bytes
  │
  ▼
Spring DispatcherServlet
  │
  ▼
OpenApiValidationInterceptorWrapper.preHandle()
  ├─ reads cached body (re-readable)
  ├─ builds Atlassian SimpleRequest
  ├─ calls OpenApiInteractionValidator.validateRequest()
  │   ├─ valid   → continue
  │   └─ invalid → throws OpenApiValidationException
  │
  ▼ (valid requests only)
Controller (@RequestBody DTO)     ← body read again from cache
  │
  ▼
Mock business logic → ResponseEntity
```

On `OpenApiValidationException`:

```
ApiValidationExceptionHandler
  ├─ extracts field paths from ValidationReport
  ├─ maps Atlassian messages to friendly messages
  └─ returns 400 JSON { code, message, errors[] }
```

---

## Dynamic Interceptor Loading

`application.yaml` drives everything — no spec path is hardcoded in Java:

```yaml
openapi:
  validation:
    specs:
      - api-name: customer
        path-pattern: /api/customers/**
        spec-location: classpath:/openapi/customer-api.yaml
      - api-name: payment
        path-pattern: /api/payments/**
        spec-location: classpath:/openapi/payment-api.yaml
```

`OpenApiValidationConfig` loops through this list at startup, builds one
`OpenApiInteractionValidator` per entry, and registers one interceptor per path pattern.
Adding a new API requires only a new YAML entry and a spec file.

---

## Customer API Validation Rules

`POST /api/customers`

| Field | Rules |
|---|---|
| `customerId` | required, maxLength 20, pattern `^[A-Z0-9]+$` |
| `firstName` | required, minLength 1, maxLength 50, letters/accents/spaces/apostrophes/hyphens |
| `lastName` | required, same as firstName |
| `customerType` | required, enum `INDIVIDUAL \| BUSINESS` |
| `status` | optional, enum `ACTIVE \| INACTIVE \| PENDING` |
| `address` | required, oneOf USAddress / InternationalAddress |
| `communicationPreferences` | required nested object |
| `tags[]` | optional array, maxItems 5, each item maxLength 20, pattern `^[A-Z0-9_]+$` |

**USAddress**: `countryCode` must be `US`, `state` must be 2-letter uppercase (`^[A-Z]{2}$`), `postalCode` pattern `^\d{5}(-?\d{4})?$`

**InternationalAddress**: `countryCode` one of `CA | IN | GB | OTHER`, `postalCode` maxLength 20 (no regex)

---

## Payment API Validation Rules

`POST /api/payments`

| Field | Rules |
|---|---|
| `paymentReference` | required, maxLength 30, pattern `^[A-Z0-9-]+$` |
| `amount` | required, number, minimum 0.01, maximum 999999.99 |
| `currency` | required, enum `USD \| CAD \| INR \| GBP` |
| `paymentMethod` | required, enum `ACH \| WIRE \| CARD \| RTP` |
| `debtor` / `creditor` | required nested objects with `accountId` (maxLength 20, `^[A-Z0-9]+$`) and `accountType` enum |
| `remittanceInfo.invoiceNumbers[]` | optional array, maxItems 10, each maxLength 30, pattern `^[A-Z0-9-]+$` |

---

## US Zip Code Validation

The pattern `^\d{5}(-?\d{4})?$` accepts:

| Input | Why valid |
|---|---|
| `20002` | 5 digits |
| `20020-1234` | 5 digits + hyphen + 4 digits |
| `200021234` | 5 digits + 4 digits (hyphen optional via `-?`) |

`ABCDE` is rejected because it contains non-digit characters.

---

## International Postal Code

No regex constraint — only `maxLength: 20`. `M5V 2A8`, `110001`, `SW1A 1AA` all pass.

---

## Limitations of OpenAPI 3.0 for Conditional Validation

OpenAPI 3.0 does not support JSON Schema `if/then/else`. The oneOf pattern used here
is the standard 3.0 approach for polymorphism. The Atlassian validator correctly validates
incoming requests against each oneOf branch and reports which branch(es) failed.

More nuanced conditional rules (e.g. "field X is required only when field Y equals Z")
require OpenAPI 3.1 (which supports full JSON Schema draft-07) or supplementary
business logic in Java.

---

## Validation Metadata API for UI Components

`GET /api/validation-metadata/{apiName}/{schemaName}`

Examples:
- `GET /api/validation-metadata/customer/CreateCustomerRequest`
- `GET /api/validation-metadata/payment/PaymentCreateRequest`

The response exposes flattened field paths, types, required flags, lengths, patterns,
enums, and `x-ui-*` vendor extensions:

```json
{
  "apiName": "customer",
  "schemaName": "CreateCustomerRequest",
  "required": ["customerId", "firstName", "lastName", "customerType", "address", "communicationPreferences"],
  "fields": {
    "firstName": {
      "type": "string",
      "required": true,
      "minLength": 1,
      "maxLength": 50,
      "pattern": "^[A-Za-zÀ-ÿ' -]+$",
      "label": "First Name",
      "message": "First name is required and can contain only letters, spaces, apostrophes, and hyphens.",
      "order": 2
    },
    "customerType": {
      "type": "string",
      "required": true,
      "enumValues": ["INDIVIDUAL", "BUSINESS"],
      "label": "Customer Type",
      "message": "Customer type must be either INDIVIDUAL or BUSINESS.",
      "order": 4
    },
    "address.postalCode": {
      "type": "string",
      "required": true,
      "conditionalRules": [
        {
          "when": { "field": "address.countryCode", "equals": "US" },
          "pattern": "^\\d{5}(-?\\d{4})?$",
          "message": "Invalid zip code. US zip code must be 5 digits, 5+4 format, or 9 digits."
        },
        {
          "when": { "field": "address.countryCode" },
          "maxLength": 20,
          "message": "Postal code must not exceed 20 characters."
        }
      ]
    },
    "remittanceInfo.invoiceNumbers[]": {
      "type": "string",
      "required": false,
      "maxLength": 30,
      "pattern": "^[A-Z0-9-]+$",
      "message": "Invoice number may contain uppercase letters, numbers, and hyphen only."
    }
  }
}
```

The `ValidationMetadataService` parses the same YAML specs used by the runtime validator,
resolves `$ref` references, flattens nested paths, and produces conditional rules for
`oneOf` schemas.

---

## Why Backend Validation Is Still Mandatory

Even with React doing client-side validation:

- API can be called directly (curl, Postman, other services) — no browser involved
- Client-side JavaScript can be disabled, manipulated, or bypassed
- The backend is the last line of defence for data integrity

The OpenAPI interceptor ensures every request is validated regardless of the caller.

---

## Business vs Schema Validation

This project uses the spec for **schema/format validation**. Business validations that
require runtime state belong in Java service code:

| Rule | Where |
|---|---|
| Required field format (regex, length) | OpenAPI spec → runtime interceptor |
| Enum membership | OpenAPI spec |
| `additionalProperties` check | OpenAPI spec |
| Customer exists in DB | Java service |
| Account has sufficient balance | Java service |
| User is authorised to create payment | Java service |
| Duplicate `paymentReference` check | Java service |
| Dynamic limits from configuration | Java service |
| External system call to verify account | Java service |

---

## How React Can Use the Metadata API

```js
fetch("/api/validation-metadata/customer/CreateCustomerRequest")
  .then(res => res.json())
  .then(metadata => {
    const { fields } = metadata;

    // Access field rules
    console.log(fields.firstName.maxLength);          // 50
    console.log(fields.firstName.pattern);            // "^[A-Za-zÀ-ÿ' -]+$"
    console.log(fields.customerType.enumValues);      // ["INDIVIDUAL", "BUSINESS"]

    // Conditional rules for postal code
    const postalRules = fields["address.postalCode"].conditionalRules;
    const countryCode = formValues["address.countryCode"];
    const activeRule = postalRules.find(r =>
      !r.when.equals || r.when.equals === countryCode
    );
    // use activeRule.pattern or activeRule.maxLength for validation
  });
```

### UI Validation Flow

```
React form loads
  │
  ▼
GET /api/validation-metadata/customer/CreateCustomerRequest
  │
  ▼
Render form fields:
  ├─ required=true → mark as mandatory
  ├─ maxLength → set input maxLength
  ├─ enumValues → render as <select> dropdown
  ├─ pattern → validate onChange, show x-ui-message on failure
  └─ conditionalRules → switch validation rule based on sibling field value
  │
  ▼
User submits → Spring Boot validates again via Atlassian interceptor
  └─ returns structured 400 if anything slips through
```

### Alternative: AJV with Generated Schema Packages

Instead of this metadata API, teams can also:
1. Publish the OpenAPI spec as an npm package
2. Use [json-schema-to-typescript](https://github.com/bcherny/json-schema-to-typescript) to generate types
3. Use [AJV](https://ajv.js.org/) to validate against the raw JSON Schema extracted from the spec

The metadata API approach is simpler for teams that want a REST call rather than a build step.

---

## How to Run

```bash
./gradlew bootRun
```

The server starts on `http://localhost:8080`.

---

## How to Run Tests

```bash
./gradlew test
```

Test report: `build/reports/tests/test/index.html`

---

## Sample Requests

### Valid customer (US address)

```bash
curl -s -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST001",
    "firstName": "John",
    "lastName": "Doe",
    "customerType": "INDIVIDUAL",
    "address": {
      "countryCode": "US",
      "addressLine1": "123 Main St",
      "city": "Washington",
      "state": "DC",
      "postalCode": "20002"
    },
    "communicationPreferences": {
      "preferredChannel": "EMAIL",
      "marketingOptIn": true
    }
  }' | jq
```

Response: `201 Created`

---

### Invalid zip code → 400

```bash
curl -s -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST001",
    "firstName": "John",
    "lastName": "Doe",
    "customerType": "INDIVIDUAL",
    "address": {
      "countryCode": "US",
      "addressLine1": "123 Main St",
      "city": "Washington",
      "state": "DC",
      "postalCode": "ABCDE"
    },
    "communicationPreferences": {
      "preferredChannel": "EMAIL",
      "marketingOptIn": true
    }
  }' | jq
```

Response:
```json
{
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "errors": [
    {
      "field": "address.postalCode",
      "message": "Invalid zip code. US zip code must be 5 digits, 5+4 format, or 9 digits."
    }
  ]
}
```

---

### Extra field rejected → 400

```bash
curl -s -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST001",
    "firstName": "John",
    "lastName": "Doe",
    "customerType": "INDIVIDUAL",
    "unknownField": "rejected",
    "address": {
      "countryCode": "US",
      "addressLine1": "123 Main St",
      "city": "Washington",
      "state": "DC",
      "postalCode": "20002"
    },
    "communicationPreferences": {
      "preferredChannel": "EMAIL",
      "marketingOptIn": true
    }
  }' | jq
```

---

### Valid payment

```bash
curl -s -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -d '{
    "paymentReference": "PAY-2024-001",
    "amount": 1500.00,
    "currency": "USD",
    "paymentMethod": "WIRE",
    "debtor": { "accountId": "DBT001", "accountType": "CHECKING" },
    "creditor": { "accountId": "CRD001", "accountType": "SAVINGS" }
  }' | jq
```

---

### Validation metadata for customer

```bash
curl -s http://localhost:8080/api/validation-metadata/customer/CreateCustomerRequest | jq
```

---

### Trigger mock 500

```bash
curl -s -X POST http://localhost:8080/api/customers \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST001",
    "firstName": "ERROR",
    "lastName": "Doe",
    "customerType": "INDIVIDUAL",
    "address": {
      "countryCode": "US",
      "addressLine1": "123 Main St",
      "city": "Washington",
      "state": "DC",
      "postalCode": "20002"
    },
    "communicationPreferences": {
      "preferredChannel": "EMAIL",
      "marketingOptIn": true
    }
  }' | jq
```

Response:
```json
{
  "code": "INTERNAL_SERVER_ERROR",
  "message": "Mock server error occurred",
  "errors": []
}
```
