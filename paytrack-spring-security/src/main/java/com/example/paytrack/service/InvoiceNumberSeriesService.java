package com.example.paytrack.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

@Service
public class InvoiceNumberSeriesService {

        private final JdbcTemplate jdbcTemplate;

        public InvoiceNumberSeriesService(
                        JdbcTemplate jdbcTemplate) {

                this.jdbcTemplate = jdbcTemplate;
        }

        public String getFinancialYear(LocalDate date) {

                int startYear = date.getMonthValue() >= 4
                                ? date.getYear()
                                : date.getYear() - 1;

                return String.format(
                                Locale.ROOT,
                                "%d-%02d",
                                startYear,
                                (startYear + 1) % 100);
        }

        @Transactional(propagation = Propagation.MANDATORY)
        public String generateNextNumber(Long organisationId) {

                return generateNextNumber(
                                organisationId,
                                LocalDate.now(ZoneId.of("Asia/Kolkata")));
        }

        @Transactional(propagation = Propagation.MANDATORY)
        String generateNextNumber(
                        Long organisationId,
                        LocalDate issueDate) {

                String financialYear = getFinancialYear(issueDate);

                String prefix = jdbcTemplate.queryForObject("""
                                                               SELECT invoice_prefix
                                FROM organisations
                                WHERE id = ?
                                FOR UPDATE
                                                                """,
                                String.class,
                                organisationId);

                if (prefix == null || prefix.isBlank()) {
                        throw new IllegalStateException(
                                        "Organisation invoice prefix is not configured");
                }

                // Create a new series if it does not exist
                jdbcTemplate.update("""
                                INSERT INTO number_series
                                (organisation_id, financial_year,
                                 prefix, current_value)
                                VALUES (?, ?, ?, 0)
                                ON CONFLICT
                                (organisation_id, financial_year, prefix)
                                DO NOTHING
                                """,
                                organisationId,
                                financialYear,
                                prefix);

                // Lock the series row
                Long currentValue = jdbcTemplate.queryForObject("""
                                SELECT current_value
                                FROM number_series
                                WHERE organisation_id = ?
                                AND financial_year = ?
                                AND prefix = ?
                                FOR UPDATE
                                """,
                                Long.class,
                                organisationId,
                                financialYear,
                                prefix);

                if (currentValue == null) {
                        throw new IllegalStateException(
                                        "Invoice number series not found");
                }

                long nextValue = currentValue + 1;

                // Update the counter
                jdbcTemplate.update("""
                                UPDATE number_series
                                SET current_value = ?
                                WHERE organisation_id = ?
                                AND financial_year = ?
                                AND prefix = ?
                                """,
                                nextValue,
                                organisationId,
                                financialYear,
                                prefix);

                // Return the final invoice number
                return String.format(
                                Locale.ROOT,
                                "%s-%s-%04d",
                                prefix,
                                financialYear,
                                nextValue);
        }
}