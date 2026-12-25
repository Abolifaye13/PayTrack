package com.example.paytrack.controller;

import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentMethod;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.service.CustomerPaymentHoldService;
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
    private final CustomerRepository customerRepository;
    private final CustomerPaymentHoldService paymentHoldService;

    public PaymentController(
            PaymentService paymentService,
            AppUserRepository appUserRepository,
            CustomerRepository customerRepository,
            CustomerPaymentHoldService paymentHoldService) {
        this.paymentService = paymentService;
        this.appUserRepository = appUserRepository;
        this.customerRepository = customerRepository;
        this.paymentHoldService = paymentHoldService;
    }

    @GetMapping("/pay-now-eligibility")
    public ResponseEntity<?> checkPayNowEligibility(
            @RequestParam Long customerId,
            Authentication authentication) {

        if (customerId == null || customerId <= 0) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "A valid customerId is required"));
        }

        var user = appUserRepository.findByEmail(authentication.getName())
                .orElse(null);

        if (user == null || user.getOrganisation() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("error", "Authenticated organisation could not be determined"));
        }

        Long organisationId = user.getOrganisation().getId();

        boolean customerExists = customerRepository
                .findByIdAndOrganisation_Id(customerId, organisationId)
                .isPresent();

        if (!customerExists) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Customer not found"));
        }

        boolean onHold = paymentHoldService.isPaymentHoldActive(
                customerId, organisationId);

        return ResponseEntity.ok(Map.of(
                "eligible", !onHold,
                "onHold", onHold,
                "reason", onHold
                        ? "Customer has an invoice more than 60 days past due."
                        : ""
        ));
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
