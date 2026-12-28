package com.example.paytrack.reconciliation;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankStatementLine(
        String transactionId,
        LocalDate transactionDate,
        BigDecimal amount,
        String currency,
        String reference
) {
    public BankStatementLine {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("Transaction ID is required");
        }
        if (transactionDate == null) {
            throw new IllegalArgumentException("Transaction date is required");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (currency == null || !currency.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("Valid currency is required");
        }
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Reference is required");
        }

        currency = currency.toUpperCase();
        reference = reference.trim();
    }
}
