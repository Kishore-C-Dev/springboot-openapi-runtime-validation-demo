package com.kc.openapivalidationdemo.controller;

import com.kc.openapivalidationdemo.dto.PaymentCreateRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Mock Payment API. Real validation happens upstream in the OpenAPI interceptor.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    @PostMapping
    public ResponseEntity<Map<String, Object>> createPayment(
            @RequestBody PaymentCreateRequest request) {

        // Simulate an internal error trigger for testing purposes
        if ("ERROR".equals(request.getPaymentReference())) {
            throw new RuntimeException("Simulated internal server error");
        }

        return ResponseEntity.ok(Map.of(
                "paymentReference", request.getPaymentReference(),
                "message", "Payment accepted successfully"
        ));
    }
}
