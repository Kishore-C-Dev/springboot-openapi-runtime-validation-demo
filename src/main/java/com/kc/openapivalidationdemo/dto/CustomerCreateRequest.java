package com.kc.openapivalidationdemo.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

/**
 * DTO for POST /api/customers. No Bean Validation annotations — all validation
 * is enforced at runtime by the OpenAPI spec via the Atlassian validator.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public class CustomerCreateRequest {

    private String customerId;
    private String firstName;
    private String lastName;
    private String customerType;
    private String status;
    private Map<String, Object> address;
    private Map<String, Object> communicationPreferences;
    private List<String> tags;

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Map<String, Object> getAddress() { return address; }
    public void setAddress(Map<String, Object> address) { this.address = address; }

    public Map<String, Object> getCommunicationPreferences() { return communicationPreferences; }
    public void setCommunicationPreferences(Map<String, Object> communicationPreferences) {
        this.communicationPreferences = communicationPreferences;
    }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}
