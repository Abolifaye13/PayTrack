package com.example.paytrack.reconciliation;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentCandidate(
        Long paymentId,
        LocalDate paymentDate,
        BigDecimal amount,
        String currency,
        String reference
) {
    public PaymentCandidate {
        if (paymentId == null || paymentId <= 0) {
            throw new IllegalArgumentException("Valid payment ID is required");
        }
        if (paymentDate == null) {
            throw new IllegalArgumentException("Payment date is required");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        if (currency == null || !currency.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("Valid currency is required");
        }
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }

        currency = currency.toUpperCase();
        reference = reference.trim();
    }
}
