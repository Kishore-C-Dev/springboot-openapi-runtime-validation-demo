package com.kc.openapivalidationdemo.controller;

import com.kc.openapivalidationdemo.dto.CustomerCreateRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Mock Customer API. Real validation happens upstream in the OpenAPI interceptor;
 * by the time this controller runs, the request is schema-valid.
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    @PostMapping
    public ResponseEntity<Map<String, Object>> createCustomer(
            @RequestBody CustomerCreateRequest request) {

        // Simulate an internal error trigger for testing purposes
        if ("ERROR".equals(request.getFirstName())) {
            throw new RuntimeException("Simulated internal server error");
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "customerId", request.getCustomerId(),
                        "message", "Customer created successfully"
                ));
    }
}
