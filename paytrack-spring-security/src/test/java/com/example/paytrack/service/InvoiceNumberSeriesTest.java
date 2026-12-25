package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class InvoiceNumberSeriesTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Test
    void twentyParallelRequestsGenerateConsecutiveInvoiceNumbers()
            throws Exception {

        Organisation organisation = new Organisation();

        organisation.setName(
                "Number-Series-Test-" + UUID.randomUUID()
        );

        organisation = organisationRepository
                .saveAndFlush(organisation);

        Customer customer = new Customer();
        customer.setName("Number Series Test Customer");
        customer.setEmail("number-series-" + UUID.randomUUID() + "@test.com");
        customer.setOrganisation(organisation);
        customer = customerRepository.saveAndFlush(customer);

        int requestCount = 20;

        List<Long> invoiceIds = new ArrayList<>();

        // Create 20 draft invoices
        for (int i = 0; i < requestCount; i++) {

            Invoice invoice = new Invoice();

            invoice.setInvoiceNumber(
                    "DRAFT-" + UUID.randomUUID()
            );

            invoice.setOrganisation(organisation);
            invoice.setCustomer(customer);
            invoice.setCurrency("INR");
            invoice.setSupplierState("Maharashtra");
            invoice.setCustomerState("Maharashtra");
            invoice.setRetentionPercentage(BigDecimal.ZERO);

            InvoiceLine line = new InvoiceLine();


            line.setQuantity(new BigDecimal("2"));
            line.setUnitPrice(new BigDecimal("500"));
            line.setDiscount(BigDecimal.ZERO);
            line.setGstRate(new BigDecimal("18"));
            line.setCurrency("INR");

            Invoice draft = invoiceService.createDraft(
                    invoice, List.of(line)
            );

            invoiceIds.add(draft.getId());
        }

        ExecutorService executor =
                Executors.newFixedThreadPool(requestCount);

        CountDownLatch ready =
                new CountDownLatch(requestCount);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();

        List<String> invoiceNumbers = new ArrayList<>();

        try {

            // Prepare 20 simultaneous issue requests
            for (Long invoiceId : invoiceIds) {

                futures.add(executor.submit(() -> {

                    ready.countDown();
                    start.await();

                    Invoice issued =
                            invoiceService.issueInvoice(invoiceId);

                    assertEquals("ISSUED", issued.getStatus());

                    return issued.getInvoiceNumber();
                }));
            }

            assertTrue(ready.await(30, TimeUnit.SECONDS));

            // Release all threads together
            start.countDown();

            for (Future<String> future : futures) {

                invoiceNumbers.add(
                        future.get(60, TimeUnit.SECONDS)
                );
            }

        } finally {

            start.countDown();
            executor.shutdownNow();
        }

        // Verify all 20 requests succeeded
        assertEquals(requestCount, invoiceNumbers.size());

        // Verify no duplicate numbers
        assertEquals(
                requestCount,
                new HashSet<>(invoiceNumbers).size()
        );

        LocalDate today =
                LocalDate.now(ZoneId.of("Asia/Kolkata"));

        int startYear = today.getMonthValue() >= 4
                ? today.getYear()
                : today.getYear() - 1;

        String financialYear = String.format(
                "%d-%02d",
                startYear,
                (startYear + 1) % 100
        );

        Set<String> expectedNumbers = new HashSet<>();

        for (int i = 1; i <= requestCount; i++) {

            expectedNumbers.add(String.format(
                    "INV-%s-%04d", financialYear, i
            ));
        }

        // Verify there are no gaps
        assertEquals(
                expectedNumbers,
                new HashSet<>(invoiceNumbers)
        );

        System.out.println("Generated invoice numbers:");

        invoiceNumbers.stream()
                .sorted()
                .forEach(System.out::println);
    }
}