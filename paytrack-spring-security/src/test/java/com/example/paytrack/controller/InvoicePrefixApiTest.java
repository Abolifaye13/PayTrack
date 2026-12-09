package com.example.paytrack.controller;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.service.InvoiceService;
import com.example.paytrack.service.InvoiceNumberSeriesService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest
@AutoConfigureMockMvc
class InvoicePrefixApiTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Autowired
        private OrganisationRepository organisationRepository;

        @Autowired
        private InvoiceService invoiceService;

        @Autowired
        private InvoiceNumberSeriesService numberSeriesService;

        private static final String ENDPOINT = "/api/organisations/invoice-prefix";

        private Organisation organisationA;
        private Organisation organisationB;

        private String adminA;
        private String adminB;
        private String normalUser;

        @BeforeEach
        void setup() {

                organisationA = createOrganisation();
                organisationB = createOrganisation();

                adminA = createUser(organisationA, "ADMIN");
                adminB = createUser(organisationB, "ADMIN");
                normalUser = createUser(organisationA, "USER");
        }

        private Organisation createOrganisation() {

                Organisation organisation = new Organisation();

                organisation.setName(
                                "Prefix-API-Test-" + UUID.randomUUID());

                return organisationRepository.saveAndFlush(
                                organisation);
        }

        private String createUser(
                        Organisation organisation,
                        String role) {

                String email = UUID.randomUUID() + "@test.paytrack.com";

                jdbcTemplate.update("""
                                INSERT INTO app_users
                                (name, email, password, role, organisation_id)
                                VALUES (?, ?, ?, ?, ?)
                                """,
                                "Prefix API Test User",
                                email,
                                "unused-test-password",
                                role,
                                organisation.getId());

                return email;
        }

        private String readStoredPrefix(Long organisationId) {

                return jdbcTemplate.queryForObject("""
                                SELECT invoice_prefix
                                FROM organisations
                                WHERE id = ?
                                """,
                                String.class,
                                organisationId);
        }

        private Invoice createIssuedInvoice(
                        Organisation organisation) {

                Invoice invoice = new Invoice();

                invoice.setOrganisation(organisation);
                invoice.setCurrency("INR");
                invoice.setSupplierState("Maharashtra");
                invoice.setCustomerState("Maharashtra");
                invoice.setRetentionPercentage(BigDecimal.ZERO);

                InvoiceLine line = new InvoiceLine();

                line.setQuantity(BigDecimal.ONE);
                line.setUnitPrice(new BigDecimal("1000"));
                line.setDiscount(BigDecimal.ZERO);
                line.setGstRate(new BigDecimal("18"));
                line.setCurrency("INR");

                Invoice draft = invoiceService.createDraft(
                                invoice, List.of(line));

                return invoiceService.issueInvoice(draft.getId());
        }

        // Test 1: Administrator can view current prefix.

        @Test
        void administratorCanViewCurrentPrefix()
                        throws Exception {

                mockMvc.perform(
                                get(ENDPOINT)
                                                .with(user(adminA).roles("ADMIN")))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.prefix").value("INV"));
        }

        // Test 2: Administrator can configure a new prefix.

        @Test
        void administratorCanChangePrefixBeforeIssuance()
                        throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":" sales "}
                                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.prefix").value("SALES"));

                assertEquals(
                                "SALES",
                                readStoredPrefix(organisationA.getId()));
        }

        // Test 3: New invoices use the configured prefix.

        @Test
        void newInvoiceUsesConfiguredPrefix()
                        throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"PT"}
                                                                """))
                                .andExpect(status().isOk());

                Invoice invoice = createIssuedInvoice(organisationA);

                String financialYear = numberSeriesService.getFinancialYear(
                                LocalDate.now(
                                                ZoneId.of("Asia/Kolkata")));

                assertEquals(
                                "PT-" + financialYear + "-0001",
                                invoice.getInvoiceNumber());

                assertEquals("ISSUED", invoice.getStatus());
        }

        // Test 4: Invalid prefix is rejected.

        @Test
        void invalidPrefixReturnsBadRequest()
                        throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"INV@123"}
                                                                """))
                                .andExpect(status().isBadRequest());

                assertEquals(
                                "INV",
                                readStoredPrefix(organisationA.getId()));
        }

        // Test 5: Non-administrator cannot modify prefix.

        @Test
        void nonAdministratorCannotChangePrefix()
                        throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(normalUser).roles("USER"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"SALES"}
                                                                """))
                                .andExpect(status().isForbidden());

                assertEquals(
                                "INV",
                                readStoredPrefix(organisationA.getId()));
        }

        // Test 6: Prefix cannot change after numbering starts.

        @Test
        void prefixChangeAfterIssuanceReturnsConflict()
                        throws Exception {

                Invoice firstInvoice = createIssuedInvoice(organisationA);

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"SALES"}
                                                                """))
                                .andExpect(status().isConflict());

                assertEquals(
                                "INV",
                                readStoredPrefix(organisationA.getId()));

                Invoice secondInvoice = createIssuedInvoice(organisationA);

                String financialYear = numberSeriesService.getFinancialYear(
                                LocalDate.now(
                                                ZoneId.of("Asia/Kolkata")));

                assertEquals(
                                "INV-" + financialYear + "-0001",
                                firstInvoice.getInvoiceNumber());

                assertEquals(
                                "INV-" + financialYear + "-0002",
                                secondInvoice.getInvoiceNumber());
        }

        // Test 7: Saving the same prefix remains allowed.

        @Test
        void samePrefixCanBeSubmittedAfterIssuance()
                        throws Exception {

                createIssuedInvoice(organisationA);

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"INV"}
                                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.prefix").value("INV"));
        }

        // Test 8: Prefix configuration is tenant isolated.

        @Test
        void changingPrefixDoesNotAffectAnotherOrganisation()
                        throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"prefix":"SALES"}
                                                                """))
                                .andExpect(status().isOk());

                mockMvc.perform(
                                get(ENDPOINT)
                                                .with(user(adminB).roles("ADMIN")))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.prefix").value("INV"));

                assertEquals(
                                "SALES",
                                readStoredPrefix(organisationA.getId()));

                assertEquals(
                                "INV",
                                readStoredPrefix(organisationB.getId()));
        }

        // Test 9: Wrong input is rejected and prefix stays unchanged.

        @ParameterizedTest
        @ValueSource(strings = {
                        "{\"prefix\":\"INV 123\"}", 
                        "{\"prefix\":\"INV-1\"}", 
                        "{\"prefix\":\"\"}", // empty
                        "{\"prefix\":\"   \"}", // blank
                        "{\"prefix\":null}", // null
                        "{}", // missing field
                        "{\"prefix\":\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\"}",
                        "not-json" // malformed body
        })
        void wrongInputIsRejected(String body) throws Exception {

                mockMvc.perform(
                                put(ENDPOINT).with(csrf())
                                                .with(user(adminA).roles("ADMIN"))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(body))
                                .andExpect(status().isBadRequest());

                assertEquals(
                                "INV",
                                readStoredPrefix(organisationA.getId()));
        }
}