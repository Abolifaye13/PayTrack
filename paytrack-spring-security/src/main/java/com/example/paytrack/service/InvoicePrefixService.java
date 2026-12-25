package com.example.paytrack.service;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.Organisation;
import com.example.paytrack.repository.AppUserRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class InvoicePrefixService {

    private final JdbcTemplate jdbcTemplate;
    private final AppUserRepository appUserRepository;
    private final InvoiceNumberSeriesService numberSeriesService;

    public InvoicePrefixService(
            JdbcTemplate jdbcTemplate,
            AppUserRepository appUserRepository,
            InvoiceNumberSeriesService numberSeriesService) {

        this.jdbcTemplate = jdbcTemplate;
        this.appUserRepository = appUserRepository;
        this.numberSeriesService = numberSeriesService;
    }

    private AppUser getUser(String email) {

        return appUserRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"));
    }

    @Transactional(readOnly = true)
    public String getPrefix(String email) {

        AppUser user = getUser(email);

        return jdbcTemplate.queryForObject("""
                SELECT invoice_prefix
                FROM organisations
                WHERE id = ?
                """,
                String.class,
                user.getOrganisation().getId());
    }

    @Transactional
    public String updatePrefix(
            String email,
            String requestedPrefix) {

        AppUser user = getUser(email);

        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can change invoice prefixes");
        }

        Long organisationId =
                user.getOrganisation().getId();

        Organisation validator = new Organisation();

        try {

            validator.setInvoicePrefix(requestedPrefix);

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage());
        }

        String newPrefix = validator.getInvoicePrefix();

        String currentPrefix =
                jdbcTemplate.queryForObject("""
                        SELECT invoice_prefix
                        FROM organisations
                        WHERE id = ?
                        FOR UPDATE
                        """,
                        String.class,
                        organisationId);

        // Repeating the same configuration is allowed.
        if (newPrefix.equals(currentPrefix)) {
            return currentPrefix;
        }

        String financialYear =
                numberSeriesService.getFinancialYear(
                        LocalDate.now(
                                ZoneId.of("Asia/Kolkata")));

        Boolean numberingStarted =
                jdbcTemplate.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM number_series
                            WHERE organisation_id = ?
                            AND financial_year = ?
                            AND current_value > 0
                        )
                        """,
                        Boolean.class,
                        organisationId,
                        financialYear);

        if (Boolean.TRUE.equals(numberingStarted)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invoice prefix cannot be changed after numbering has started in the current financial year");
        }

        jdbcTemplate.update("""
                UPDATE organisations
                SET invoice_prefix = ?
                WHERE id = ?
                """,
                newPrefix,
                organisationId);

        return newPrefix;
    }
}