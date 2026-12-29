
package com.example.paytrack.reconciliation;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BankStatementDatasetEvaluationTest {

    private final BankStatementMatchingService service =
            new BankStatementMatchingService();

    private List<String[]> readCsv(String fileName) throws Exception {
        String resource = "/reconciliation/" + fileName;

        try (var stream = getClass().getResourceAsStream(resource)) {
            assertNotNull(stream, "Missing dataset: " + fileName);

            try (var reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {

                return reader.lines()
                        .skip(1)
                        .map(line -> Arrays.stream(line.split(",", -1))
                                .map(value -> value.replaceAll("^\"|\"$", ""))
                                .toArray(String[]::new))
                        .toList();
            }
        }
    }

    @Test
    void evaluateSynthetic500LineStatement() throws Exception {

        List<BankStatementLine> statement =
                readCsv("statement-lines.csv")
                        .stream()
                        .map(row -> new BankStatementLine(
                                row[1],
                                LocalDate.parse(row[2]),
                                new BigDecimal(row[3]),
                                row[4],
                                row[5]
                        ))
                        .toList();

        List<PaymentCandidate> payments =
                readCsv("payment-candidates.csv")
                        .stream()
                        .map(row -> new PaymentCandidate(
                                Long.parseLong(row[0]),
                                LocalDate.parse(row[1]),
                                new BigDecimal(row[2]),
                                row[3],
                                row[4]
                        ))
                        .toList();

        List<String[]> truth = readCsv("ground-truth.csv");

        List<StatementMatchResult> results =
                service.matchAll(statement, payments);

        assertEquals(500, statement.size());
        assertEquals(450, payments.size());
        assertEquals(500, truth.size());
        assertEquals(500, results.size());

        int matched = 0;
        int falseMatches = 0;

        for (int i = 0; i < results.size(); i++) {

            StatementMatchResult actual = results.get(i);
            String[] expected = truth.get(i);

            MatchingStatus expectedStatus =
                    MatchingStatus.valueOf(expected[1]);

            assertEquals(
                    expectedStatus,
                    actual.status(),
                    "Status mismatch at statement line " + (i + 1)
            );

            if (actual.status() == MatchingStatus.MATCHED) {
                matched++;

                long expectedPaymentId =
                        Long.parseLong(expected[2]);

                if (!Long.valueOf(expectedPaymentId)
                        .equals(actual.matchedPaymentId())) {
                    falseMatches++;
                }
            }
        }

        double automaticMatchRate =
                (matched * 100.0) / statement.size();

        System.out.println("===== 500-LINE SYNTHETIC EVALUATION =====");
        System.out.println("Total statement lines: " + statement.size());
        System.out.println("Payment candidates: " + payments.size());
        System.out.println("Automatic matches: " + matched);
        System.out.println("Automatic match rate: "
                + automaticMatchRate + "%");
        System.out.println("False matches: " + falseMatches);

        assertEquals(400, matched);
        assertEquals(0, falseMatches);
        assertEquals(80.0, automaticMatchRate, 0.001);
    }
}
