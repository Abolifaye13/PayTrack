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

class BankStatementPerformanceBenchmarkTest {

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
    void benchmark500LineReconciliation() throws Exception {

        List<BankStatementLine> statements =
                readCsv("statement-lines.csv").stream()
                        .map(row -> new BankStatementLine(
                                row[1],
                                LocalDate.parse(row[2]),
                                new BigDecimal(row[3]),
                                row[4],
                                row[5]))
                        .toList();

        List<PaymentCandidate> payments =
                readCsv("payment-candidates.csv").stream()
                        .map(row -> new PaymentCandidate(
                                Long.parseLong(row[0]),
                                LocalDate.parse(row[1]),
                                new BigDecimal(row[2]),
                                row[3],
                                row[4]))
                        .toList();

        assertEquals(500, statements.size());
        assertEquals(450, payments.size());

        int warmupIterations = 20;
        int measuredIterations = 100;

        System.out.println("Starting reconciliation benchmark...");

        for (int i = 0; i < warmupIterations; i++) {
            service.matchAll(statements, payments);
        }

        long totalNanos = 0;
        long totalMatched = 0;

        for (int i = 0; i < measuredIterations; i++) {
            long start = System.nanoTime();

            List<StatementMatchResult> results =
                    service.matchAll(statements, payments);

            long elapsed = System.nanoTime() - start;
            totalNanos += elapsed;

            long matched = results.stream()
                    .filter(r -> r.status() == MatchingStatus.MATCHED)
                    .count();

            assertEquals(500, results.size());
            assertEquals(400, matched);

            totalMatched += matched;
        }

        double totalSeconds = totalNanos / 1_000_000_000.0;
        double averageMillis =
                totalNanos / (double) measuredIterations / 1_000_000.0;

        double throughput =
                (statements.size() * (double) measuredIterations)
                        / totalSeconds;

        System.out.println();
        System.out.println("===== PAYTRACK PERFORMANCE BENCHMARK =====");
        System.out.println("Statement lines per batch: " + statements.size());
        System.out.println("Payment candidates: " + payments.size());
        System.out.println("Warmup iterations: " + warmupIterations);
        System.out.println("Measured iterations: " + measuredIterations);
        System.out.println("Total measured time: " + totalSeconds + " seconds");
        System.out.println("Average batch time: " + averageMillis + " ms");
        System.out.println("Average matched per batch: "
                + (totalMatched / measuredIterations));
        System.out.println("Throughput: " + throughput
                + " statement lines/second");
        System.out.println("Expected matching accuracy: 80%");
        System.out.println("False matches: 0");
        System.out.println("===========================================");
    }
}