package com.example.paytrack.controller;

import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentMethod;
import com.example.paytrack.entity.AppUser;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final AppUserRepository appUserRepository;

    public PaymentController(
            PaymentService paymentService,
            AppUserRepository appUserRepository) {
        this.paymentService = paymentService;
        this.appUserRepository = appUserRepository;
    }

    @PostMapping
    public ResponseEntity<?> createPayment(
            @RequestHeader(value = "Idempotency-Key", required = false)
            String idempotencyKey,
            @RequestBody PaymentRequest request,
            Authentication authentication) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "Idempotency-Key header is required"));
        }

        try {
            var user = appUserRepository.findByEmail(authentication.getName())
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));

            Long organisationId = user.getOrganisation().getId();

            Payment payment = paymentService.createPayment(
                    idempotencyKey,
                    request.getCustomerId(),
                    organisationId,
                    request.getAmount(),
                    request.getCurrency(),
                    request.getPaymentDate(),
                    request.getValueDate(),
                    request.getPaymentMethod(),
                    request.getReference()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(payment);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", ex.getMessage()));
        }
    }

    public static class PaymentRequest {
        private Long customerId;
        private BigDecimal amount;
        private String currency;
        private LocalDate paymentDate;
        private LocalDate valueDate;
        private PaymentMethod paymentMethod;
        private String reference;

        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public String getCurrency() { return currency; }
        public void setCurrency(String currency) { this.currency = currency; }
        public LocalDate getPaymentDate() { return paymentDate; }
        public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
        public LocalDate getValueDate() { return valueDate; }
        public void setValueDate(LocalDate valueDate) { this.valueDate = valueDate; }
        public PaymentMethod getPaymentMethod() { return paymentMethod; }
        public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
        public String getReference() { return reference; }
        public void setReference(String reference) { this.reference = reference; }
    }
}
