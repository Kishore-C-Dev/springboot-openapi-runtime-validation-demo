package com.kc.openapivalidationdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ValidationMetadataApiTest {

    @Autowired
    MockMvc mockMvc;

    // ── Customer schema ───────────────────────────────────────────────────

    @Test
    void customerSchema_returns200() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiName").value("customer"))
                .andExpect(jsonPath("$.schemaName").value("CreateCustomerRequest"));
    }

    @Test
    void customerSchema_firstNameMaxLength50() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.firstName.maxLength").value(50));
    }

    @Test
    void customerSchema_firstNamePatternPresent() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.firstName.pattern").exists());
    }

    @Test
    void customerSchema_firstNameIsRequired() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.firstName.required").value(true));
    }

    @Test
    void customerSchema_customerTypeEnumValues() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.customerType.enumValues").isArray())
                .andExpect(jsonPath("$.fields.customerType.enumValues[0]").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.fields.customerType.enumValues[1]").value("BUSINESS"));
    }

    @Test
    void customerSchema_addressPostalCodeHasConditionalRules() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/CreateCustomerRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields['address.postalCode'].conditionalRules").isArray())
                .andExpect(jsonPath("$.fields['address.postalCode'].conditionalRules[0].when").exists());
    }

    // ── Payment schema ────────────────────────────────────────────────────

    @Test
    void paymentSchema_returns200() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/payment/PaymentCreateRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiName").value("payment"))
                .andExpect(jsonPath("$.schemaName").value("PaymentCreateRequest"));
    }

    @Test
    void paymentSchema_paymentReferenceMaxLength30() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/payment/PaymentCreateRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.paymentReference.maxLength").value(30));
    }

    @Test
    void paymentSchema_paymentMethodEnumValues() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/payment/PaymentCreateRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields.paymentMethod.enumValues").isArray())
                .andExpect(jsonPath("$.fields.paymentMethod.enumValues[0]").value("ACH"));
    }

    @Test
    void paymentSchema_debtorAccountIdPatternPresent() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/payment/PaymentCreateRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fields['debtor.accountId'].pattern").exists());
    }

    // ── 404 cases ─────────────────────────────────────────────────────────

    @Test
    void unknownApiName_returns404() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/unknown/CreateCustomerRequest"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownSchemaName_returns404() throws Exception {
        mockMvc.perform(get("/api/validation-metadata/customer/NoSuchSchema"))
                .andExpect(status().isNotFound());
    }
}
