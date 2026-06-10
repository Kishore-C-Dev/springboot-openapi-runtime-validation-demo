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
class PaymentApiValidationTest {

    @Autowired
    MockMvc mockMvc;

    // ── Valid payment ─────────────────────────────────────────────────────

    @Test
    void validPayment_returns200() throws Exception {
        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validPayment("PAY-001")))
                .andExpect(status().isOk());
    }

    // ── Missing paymentReference ──────────────────────────────────────────

    @Test
    void missingPaymentReference_returns400() throws Exception {
        String body = """
            {
              "amount": 100.00,
              "currency": "USD",
              "paymentMethod": "ACH",
              "debtor": { "accountId": "ACC001", "accountType": "CHECKING" },
              "creditor": { "accountId": "ACC002", "accountType": "SAVINGS" }
            }""";

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Invalid paymentMethod enum ────────────────────────────────────────

    @Test
    void invalidPaymentMethodEnum_returns400() throws Exception {
        String body = """
            {
              "paymentReference": "PAY-001",
              "amount": 100.00,
              "currency": "USD",
              "paymentMethod": "BITCOIN",
              "debtor": { "accountId": "ACC001", "accountType": "CHECKING" },
              "creditor": { "accountId": "ACC002", "accountType": "SAVINGS" }
            }""";

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── paymentReference with invalid characters ──────────────────────────

    @Test
    void paymentReferenceWithInvalidCharacters_returns400() throws Exception {
        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validPayment("pay_lowercase_invalid")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── invoiceNumbers item exceeds maxLength ─────────────────────────────

    @Test
    void invoiceNumberItemExceedsMaxLength_returns400() throws Exception {
        String longInvoice = "A".repeat(31); // maxLength is 30
        String body = """
            {
              "paymentReference": "PAY-001",
              "amount": 100.00,
              "currency": "USD",
              "paymentMethod": "ACH",
              "debtor": { "accountId": "ACC001", "accountType": "CHECKING" },
              "creditor": { "accountId": "ACC002", "accountType": "SAVINGS" },
              "remittanceInfo": {
                "invoiceNumbers": ["%s"]
              }
            }""".formatted(longInvoice);

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── Extra unknown JSON field ──────────────────────────────────────────

    @Test
    void extraUnknownField_returns400() throws Exception {
        String body = """
            {
              "paymentReference": "PAY-001",
              "amount": 100.00,
              "currency": "USD",
              "paymentMethod": "ACH",
              "unknownField": "rejected",
              "debtor": { "accountId": "ACC001", "accountType": "CHECKING" },
              "creditor": { "accountId": "ACC002", "accountType": "SAVINGS" }
            }""";

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ── paymentReference = ERROR triggers 500 ────────────────────────────

    @Test
    void paymentReferenceError_returns500() throws Exception {
        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validPayment("ERROR")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String validPayment(String reference) {
        return """
            {
              "paymentReference": "%s",
              "amount": 100.00,
              "currency": "USD",
              "paymentMethod": "ACH",
              "debtor": { "accountId": "ACC001", "accountType": "CHECKING" },
              "creditor": { "accountId": "ACC002", "accountType": "SAVINGS" }
            }""".formatted(reference);
    }
}
