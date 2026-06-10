package com.kc.openapivalidationdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerApiValidationTest {

    @Autowired
    MockMvc mockMvc;

    // ── Valid US zip: 5 digits ─────────────────────────────────────────────

    @Test
    void validUsCustomerWith5DigitZip_returns201() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildUsCustomer("20002")))
                .andExpect(status().isCreated());
    }

    // ── Valid US zip: 5+4 hyphenated ──────────────────────────────────────

    @Test
    void validUsCustomerWithHyphenated9DigitZip_returns201() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildUsCustomer("20020-1234")))
                .andExpect(status().isCreated());
    }

    // ── Valid US zip: 9 digits no hyphen ──────────────────────────────────

    @Test
    void validUsCustomerWith9DigitZip_returns201() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildUsCustomer("200021234")))
                .andExpect(status().isCreated());
    }

    // ── Invalid US zip ────────────────────────────────────────────────────

    @Test
    void invalidUsZip_returns400WithHelpfulMessage() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildUsCustomer("ABCDE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors").isArray());
    }

    // ── Missing firstName ─────────────────────────────────────────────────

    @Test
    void missingFirstName_returns400() throws Exception {
        String body = """
            {
              "customerId": "CUST001",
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
            }""";

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── firstName exceeds maxLength ────────────────────────────────────────

    @Test
    void firstNameExceedsMaxLength_returns400() throws Exception {
        String longName = "A".repeat(51);
        String body = buildUsCustomerWithFirstName(longName, "20002");

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Invalid customerType enum ──────────────────────────────────────────

    @Test
    void invalidCustomerTypeEnum_returns400() throws Exception {
        String body = """
            {
              "customerId": "CUST001",
              "firstName": "John",
              "lastName": "Doe",
              "customerType": "UNKNOWN_TYPE",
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
            }""";

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Extra unknown field rejected (additionalProperties: false) ─────────

    @Test
    void extraUnknownField_returns400() throws Exception {
        String body = """
            {
              "customerId": "CUST001",
              "firstName": "John",
              "lastName": "Doe",
              "customerType": "INDIVIDUAL",
              "unknownExtraField": "should-be-rejected",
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
            }""";

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Valid international address ───────────────────────────────────────

    @Test
    void validInternationalAddress_returns201() throws Exception {
        String body = """
            {
              "customerId": "CUST002",
              "firstName": "Marie",
              "lastName": "Dupont",
              "customerType": "INDIVIDUAL",
              "address": {
                "countryCode": "CA",
                "addressLine1": "456 Maple Ave",
                "city": "Toronto",
                "state": "ON",
                "postalCode": "M5V 2A8"
              },
              "communicationPreferences": {
                "preferredChannel": "SMS",
                "marketingOptIn": false
              }
            }""";

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated());
    }

    // ── firstName = ERROR triggers 500 ────────────────────────────────────

    @Test
    void firstNameError_returns500() throws Exception {
        String body = buildUsCustomerWithFirstName("ERROR", "20002");

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
    }

    // ── Invalid customerType and missing required field together ───────────

    @Test
    void invalidCustomerIdPattern_returns400() throws Exception {
        String body = """
            {
              "customerId": "cust-invalid-lowercase",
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
            }""";

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Invalid US state code (more than 2 chars) ─────────────────────────

    @Test
    void invalidUsStateCode_returns400() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildUsCustomerWithState("DISTRICT", "20002")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String buildUsCustomer(String postalCode) {
        return buildUsCustomerWithFirstName("John", postalCode);
    }

    private String buildUsCustomerWithFirstName(String firstName, String postalCode) {
        return buildUsCustomerWithState("DC", postalCode)
                .replace("\"firstName\": \"John\"", "\"firstName\": \"" + firstName + "\"");
    }

    private String buildUsCustomerWithState(String state, String postalCode) {
        return """
            {
              "customerId": "CUST001",
              "firstName": "John",
              "lastName": "Doe",
              "customerType": "INDIVIDUAL",
              "address": {
                "countryCode": "US",
                "addressLine1": "123 Main St",
                "city": "Washington",
                "state": "%s",
                "postalCode": "%s"
              },
              "communicationPreferences": {
                "preferredChannel": "EMAIL",
                "marketingOptIn": true
              }
            }""".formatted(state, postalCode);
    }
}
