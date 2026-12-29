package com.example.paytrack.reconciliation;

public record StatementMatchResult(
        String transactionId,
        MatchingStatus status,
        Long matchedPaymentId,
        String reason
) {
    public StatementMatchResult {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("Transaction ID is required");
        }
        if (status == null) {
            throw new IllegalArgumentException("Matching status is required");
        }
        if (status == MatchingStatus.MATCHED && matchedPaymentId == null) {
            throw new IllegalArgumentException("Matched payment ID is required");
        }
        if (status != MatchingStatus.MATCHED && matchedPaymentId != null) {
            throw new IllegalArgumentException("Payment ID is only allowed for matched results");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason is required");
        }
    }
}
