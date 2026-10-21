package com.compadres.payments.controller;

import java.util.List;
import java.util.UUID;

import com.compadres.payments.dto.CreatePaymentRequest;
import com.compadres.payments.dto.CreatePaymentResponse;
import com.compadres.payments.dto.MarkPaymentPaidRequest;
import com.compadres.payments.dto.PaymentResponse;
import com.compadres.payments.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping({"/payments", "/payment"})
    public ResponseEntity<CreatePaymentResponse> createPayment(@Valid @RequestBody CreatePaymentRequest request) {
        CreatePaymentResponse response = paymentService.createPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/payments/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable UUID id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }

    @GetMapping("/payments/project/{projectId}")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByProjectId(@PathVariable UUID projectId) {
        return ResponseEntity.ok(paymentService.getPaymentsByProjectId(projectId));
    }

    @GetMapping("/payments/contract/{contractId}")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByContractId(@PathVariable UUID contractId) {
        return ResponseEntity.ok(paymentService.getPaymentsByContractId(contractId));
    }

    @PatchMapping("/payments/{id}/pay")
    public ResponseEntity<PaymentResponse> markPaymentAsPaid(
            @PathVariable UUID id,
            @RequestBody(required = false) MarkPaymentPaidRequest request) {
        return ResponseEntity.ok(paymentService.markPaymentAsPaid(id, request));
    }

    @DeleteMapping("/payments/{id}")
    public ResponseEntity<Void> deletePayment(@PathVariable UUID id) {
        paymentService.deletePayment(id);
        return ResponseEntity.noContent().build();
    }
}
