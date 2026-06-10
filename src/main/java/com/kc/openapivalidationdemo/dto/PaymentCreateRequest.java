package com.kc.openapivalidationdemo.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.Map;

/**
 * DTO for POST /api/payments. No Bean Validation annotations — all validation
 * is enforced at runtime by the OpenAPI spec via the Atlassian validator.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public class PaymentCreateRequest {

    private String paymentReference;
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
    private String paymentStatus;
    private Map<String, Object> debtor;
    private Map<String, Object> creditor;
    private Map<String, Object> remittanceInfo;
    private Map<String, Object> risk;

    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public Map<String, Object> getDebtor() { return debtor; }
    public void setDebtor(Map<String, Object> debtor) { this.debtor = debtor; }

    public Map<String, Object> getCreditor() { return creditor; }
    public void setCreditor(Map<String, Object> creditor) { this.creditor = creditor; }

    public Map<String, Object> getRemittanceInfo() { return remittanceInfo; }
    public void setRemittanceInfo(Map<String, Object> remittanceInfo) { this.remittanceInfo = remittanceInfo; }

    public Map<String, Object> getRisk() { return risk; }
    public void setRisk(Map<String, Object> risk) { this.risk = risk; }
}
