package com.example.paytrack.controller;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.service.InvoiceService;
import com.example.paytrack.service.InvoiceNumberSeriesService;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;


@SpringBootTest
@AutoConfigureMockMvc
class InvoiceConcurrencyApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceNumberSeriesService numberSeriesService;

    private Organisation createOrganisation() {

        Organisation organisation = new Organisation();

        organisation.setName(
                "Concurrency-API-Test-" + UUID.randomUUID());

        return organisationRepository.saveAndFlush(
                organisation);
    }

    private String createAdmin(Organisation organisation) {

        String email =
                UUID.randomUUID() + "@test.paytrack.com";

        jdbcTemplate.update("""
                INSERT INTO app_users
                (name, email, password, role, organisation_id)
                VALUES (?, ?, ?, ?, ?)
                """,
                "Concurrency Test Admin",
                email,
                "unused-test-password",
                "ADMIN",
                organisation.getId());

        return email;
    }

    private Long createDraft(Organisation organisation) {

        Customer customer = new Customer();
        customer.setName("Concurrency Test Customer");
        customer.setEmail("concurrency-" + UUID.randomUUID() + "@test.com");
        customer.setOrganisation(organisation);
        customer = customerRepository.saveAndFlush(customer);

        Invoice invoice = new Invoice();

        invoice.setOrganisation(organisation);
        invoice.setCustomer(customer);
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

        return draft.getId();
    }

    @Test
    void twentyParallelApiRequestsGenerateConsecutiveNumbers()
            throws Exception {

        Organisation organisation = createOrganisation();

        String adminEmail = createAdmin(organisation);

        int requestCount = 20;

        List<Long> invoiceIds = new ArrayList<>();

        // Create 20 independent draft invoices.

        for (int i = 0; i < requestCount; i++) {

            invoiceIds.add(createDraft(organisation));
        }

        ExecutorService executor =
                Executors.newFixedThreadPool(requestCount);

        CountDownLatch ready =
                new CountDownLatch(requestCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();

        List<String> invoiceNumbers = new ArrayList<>();

        try {

            // Prepare 20 concurrent API requests.

            for (Long invoiceId : invoiceIds) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    start.await();

                    String response = mockMvc.perform(
                            post("/api/invoices/{id}/issue",
                                    invoiceId).with(csrf())
                                    .with(user(adminEmail)
                                            .roles("ADMIN")))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.status")
                                    .value("ISSUED"))
                            .andExpect(jsonPath("$.invoiceNumber")
                                    .exists())
                            .andReturn()
                            .getResponse()
                            .getContentAsString();

                    return JsonPath.read(
                            response, "$.invoiceNumber");
                }));
            }

            assertTrue(
                    ready.await(30, TimeUnit.SECONDS),
                    "All request threads must be ready");

            // Start all requests together.

            start.countDown();

            for (Future<String> future : futures) {

                invoiceNumbers.add(
                        future.get(60, TimeUnit.SECONDS));
            }

        } finally {

            start.countDown();
            executor.shutdownNow();
        }

        // Verify that all 20 API requests succeeded.

        assertEquals(
                requestCount,
                invoiceNumbers.size());

        // Verify that no duplicate numbers exist.

        assertEquals(
                requestCount,
                new HashSet<>(invoiceNumbers).size());

        String financialYear =
                numberSeriesService.getFinancialYear(
                        LocalDate.now(
                                ZoneId.of("Asia/Kolkata")));

        Set<String> expectedNumbers = new HashSet<>();

        for (int i = 1; i <= requestCount; i++) {

            expectedNumbers.add(
                    String.format(
                            Locale.ROOT,
                            "INV-%s-%04d",
                            financialYear,
                            i));
        }

        // Verify that there are no gaps.

        assertEquals(
                expectedNumbers,
                new HashSet<>(invoiceNumbers));

        // Verify that all invoices are stored as ISSUED.

        Set<String> persistedNumbers = new HashSet<>();

        for (Long invoiceId : invoiceIds) {

            Invoice invoice = invoiceRepository
                    .findById(invoiceId)
                    .orElseThrow();

            assertEquals("ISSUED", invoice.getStatus());

            persistedNumbers.add(
                    invoice.getInvoiceNumber());
        }

        assertEquals(expectedNumbers, persistedNumbers);

        // Verify the final database counter.

        Long currentValue = jdbcTemplate.queryForObject("""
                SELECT current_value
                FROM number_series
                WHERE organisation_id = ?
                AND financial_year = ?
                AND prefix = ?
                """,
                Long.class,
                organisation.getId(),
                financialYear,
                "INV");

        assertEquals(
                Long.valueOf(requestCount),
                currentValue);

        System.out.println(
                "Successful concurrent API requests: "
                        + invoiceNumbers.size());

        System.out.println(
                "Invoice numbers generated through API:");

        invoiceNumbers.stream()
                .sorted()
                .forEach(System.out::println);

        System.out.println(
                "Final database counter: " + currentValue);

        System.out.println(
                "No duplicate numbers. No gaps.");
    }
}