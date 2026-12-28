package com.example.paytrack.reconciliation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BankStatementMatchingServiceTest {

    private final BankStatementMatchingService service =
            new BankStatementMatchingService();

    @Test
    void exactPaymentMatchReturnsMatched() {
        BankStatementLine line = new BankStatementLine(
                "TXN-001",
                LocalDate.of(2026, 12, 20),
                new BigDecimal("5000.00"),
                "INR",
                "PAY-REF-001"
        );

        PaymentCandidate payment = new PaymentCandidate(
                101L,
                LocalDate.of(2026, 12, 20),
                new BigDecimal("5000.00"),
                "INR",
                "PAY-REF-001"
        );

        StatementMatchResult result = service.match(line, List.of(payment));

        assertEquals(MatchingStatus.MATCHED, result.status());
        assertEquals(101L, result.matchedPaymentId());
    }

    @Test
    void missingPaymentReturnsUnmatched() {
        BankStatementLine line = new BankStatementLine(
                "TXN-002",
                LocalDate.of(2026, 12, 20),
                new BigDecimal("3000.00"),
                "INR",
                "UNKNOWN-REF"
        );

        StatementMatchResult result = service.match(line, List.of());

        assertEquals(MatchingStatus.UNMATCHED, result.status());
        assertNull(result.matchedPaymentId());
    }

    @Test
    void multipleMatchingPaymentsReturnAmbiguous() {
        BankStatementLine line = new BankStatementLine(
                "TXN-003",
                LocalDate.of(2026, 12, 20),
                new BigDecimal("2500.00"),
                "INR",
                "PAY-REF-003"
        );

        PaymentCandidate payment1 = new PaymentCandidate(
                201L, LocalDate.of(2026, 12, 20),
                new BigDecimal("2500.00"), "INR", "PAY-REF-003"
        );

        PaymentCandidate payment2 = new PaymentCandidate(
                202L, LocalDate.of(2026, 12, 21),
                new BigDecimal("2500.00"), "INR", "PAY-REF-003"
        );

        StatementMatchResult result =
                service.match(line, List.of(payment1, payment2));

        assertEquals(MatchingStatus.AMBIGUOUS, result.status());
        assertNull(result.matchedPaymentId());
    }

    @Test
    void paymentOutsideDateWindowReturnsUnmatched() {
        BankStatementLine line = new BankStatementLine(
                "TXN-004",
                LocalDate.of(2026, 12, 20),
                new BigDecimal("1500.00"),
                "INR",
                "PAY-REF-004"
        );

        PaymentCandidate payment = new PaymentCandidate(
                301L,
                LocalDate.of(2026, 12, 26),
                new BigDecimal("1500.00"),
                "INR",
                "PAY-REF-004"
        );

        StatementMatchResult result = service.match(line, List.of(payment));

        assertEquals(MatchingStatus.UNMATCHED, result.status());
    }
}
