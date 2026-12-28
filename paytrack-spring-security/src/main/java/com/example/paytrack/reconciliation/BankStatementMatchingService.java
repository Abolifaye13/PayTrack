package com.example.paytrack.reconciliation;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

public class BankStatementMatchingService {

    private static final long MAX_DATE_DIFFERENCE_DAYS = 5;

    public StatementMatchResult match(
            BankStatementLine statementLine,
            List<PaymentCandidate> paymentCandidates
    ) {
        Objects.requireNonNull(statementLine, "Statement line is required");
        Objects.requireNonNull(paymentCandidates, "Payment candidates are required");

        List<PaymentCandidate> matches = paymentCandidates.stream()
                .filter(candidate -> candidate != null)
                .filter(candidate -> candidate.reference()
                        .equalsIgnoreCase(statementLine.reference()))
                .filter(candidate -> candidate.amount()
                        .compareTo(statementLine.amount()) == 0)
                .filter(candidate -> candidate.currency()
                        .equalsIgnoreCase(statementLine.currency()))
                .filter(candidate -> Math.abs(ChronoUnit.DAYS.between(
                        statementLine.transactionDate(),
                        candidate.paymentDate()
                )) <= MAX_DATE_DIFFERENCE_DAYS)
                .toList();

        if (matches.isEmpty()) {
            return new StatementMatchResult(
                    statementLine.transactionId(),
                    MatchingStatus.UNMATCHED,
                    null,
                    "No payment matched reference, amount, currency and date"
            );
        }

        if (matches.size() > 1) {
            return new StatementMatchResult(
                    statementLine.transactionId(),
                    MatchingStatus.AMBIGUOUS,
                    null,
                    "Multiple payments matched; manual review required"
            );
        }

        PaymentCandidate matchedPayment = matches.get(0);

        return new StatementMatchResult(
                statementLine.transactionId(),
                MatchingStatus.MATCHED,
                matchedPayment.paymentId(),
                "Unique payment matched successfully"
        );
    }

    public List<StatementMatchResult> matchAll(
            List<BankStatementLine> statementLines,
            List<PaymentCandidate> paymentCandidates
    ) {
        Objects.requireNonNull(statementLines, "Statement lines are required");
        Objects.requireNonNull(paymentCandidates, "Payment candidates are required");

        java.util.Set<String> seenTransactionIds = new java.util.HashSet<>();
        List<StatementMatchResult> results = new java.util.ArrayList<>();

        for (BankStatementLine line : statementLines) {
            Objects.requireNonNull(line, "Statement line cannot be null");

            if (!seenTransactionIds.add(line.transactionId())) {
                results.add(new StatementMatchResult(
                        line.transactionId(),
                        MatchingStatus.DUPLICATE,
                        null,
                        "Duplicate transaction ID detected in statement batch"
                ));
            } else {
                results.add(match(line, paymentCandidates));
            }
        }

        return List.copyOf(results);
    }
}