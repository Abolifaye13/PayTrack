package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.invoice.CreditNote;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CreditNoteServiceTest {

    @Autowired
    private CreditNoteService creditNoteService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private Organisation createOrganisation() {

        Organisation organisation = new Organisation();

        organisation.setName(
                "Credit-Test-" + UUID.randomUUID());

        return organisationRepository.saveAndFlush(organisation);
    }

    private Invoice createInvoice(
            Organisation organisation,
            boolean issue) {

        Customer customer = new Customer();
        customer.setName("Credit Note Test Customer");
        customer.setEmail("credit-note-" + UUID.randomUUID() + "@test.com");
        customer.setOrganisation(organisation);
        customer = customerRepository.saveAndFlush(customer);

        Invoice invoice = new Invoice();

        invoice.setInvoiceNumber("DRAFT-" + UUID.randomUUID());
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
        line.setGstRate(BigDecimal.ZERO);
        line.setCurrency("INR");

        Invoice draft = invoiceService.createDraft(
                invoice, List.of(line));

        if (issue) {
            return invoiceService.issueInvoice(draft.getId());
        }

        return draft;
    }

    @Test
    void creditNoteCanBeCreatedForIssuedInvoice() {

        Organisation organisation = createOrganisation();

        Invoice invoice = createInvoice(organisation, true);

        CreditNote creditNote =
                creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisation.getId(),
                        new BigDecimal("200"),
                        "INR",
                        "Billing correction");

        assertNotNull(creditNote.getId());

        assertNotNull(creditNote.getCreditNoteNumber());

        assertEquals(
                invoice.getId(),
                creditNote.getInvoiceId());

        assertEquals(
                0,
                new BigDecimal("200")
                        .compareTo(creditNote.getAmount()));

        assertEquals("ISSUED", creditNote.getStatus());

        assertEquals(
                1,
                creditNoteService.getCreditNotesForInvoice(
                        invoice.getId(),
                        organisation.getId()).size());
    }

    @Test
    void creditNoteCannotBeCreatedForDraftInvoice() {

        Organisation organisation = createOrganisation();

        Invoice invoice = createInvoice(organisation, false);

        assertThrows(
                IllegalStateException.class,
                () -> creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisation.getId(),
                        new BigDecimal("200"),
                        "INR",
                        "Invalid draft credit"));
    }

    @Test
    void totalCreditCannotExceedInvoiceAmount() {

        Organisation organisation = createOrganisation();

        Invoice invoice = createInvoice(organisation, true);

        creditNoteService.createCreditNote(
                invoice.getId(),
                organisation.getId(),
                new BigDecimal("700"),
                "INR",
                "First correction");

        assertThrows(
                IllegalArgumentException.class,
                () -> creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisation.getId(),
                        new BigDecimal("400"),
                        "INR",
                        "Excessive correction"));
    }

    @Test
    void creditNoteCannotUseDifferentCurrency() {

        Organisation organisation = createOrganisation();

        Invoice invoice = createInvoice(organisation, true);

        assertThrows(
                IllegalArgumentException.class,
                () -> creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisation.getId(),
                        new BigDecimal("200"),
                        "USD",
                        "Invalid currency"));
    }

    @Test
    void anotherOrganisationCannotCreateCreditNote() {

        Organisation organisationA = createOrganisation();
        Organisation organisationB = createOrganisation();

        Invoice invoice = createInvoice(organisationA, true);

        assertThrows(
                IllegalArgumentException.class,
                () -> creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisationB.getId(),
                        new BigDecimal("200"),
                        "INR",
                        "Unauthorised credit"));
    }

    @Test
    void concurrentCreditNotesCannotExceedInvoiceTotal()
            throws Exception {

        Organisation organisation = createOrganisation();

        Invoice invoice = createInvoice(organisation, true);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> request = () -> {

            ready.countDown();
            start.await();

            try {

                creditNoteService.createCreditNote(
                        invoice.getId(),
                        organisation.getId(),
                        new BigDecimal("700"),
                        "INR",
                        "Concurrent correction");

                return true;

            } catch (IllegalArgumentException e) {

                if ("Total credit notes cannot exceed invoice total"
                        .equals(e.getMessage())) {
                    return false;
                }

                throw e;
            }
        };

        try {

            Future<Boolean> first = executor.submit(request);
            Future<Boolean> second = executor.submit(request);

            assertTrue(ready.await(30, TimeUnit.SECONDS));

            start.countDown();

            boolean firstResult =
                    first.get(60, TimeUnit.SECONDS);

            boolean secondResult =
                    second.get(60, TimeUnit.SECONDS);

            assertNotEquals(firstResult, secondResult);

            List<CreditNote> creditNotes =
                    creditNoteService.getCreditNotesForInvoice(
                            invoice.getId(),
                            organisation.getId());

            assertEquals(1, creditNotes.size());

            assertEquals(
                    0,
                    new BigDecimal("700")
                            .compareTo(
                                    creditNotes.get(0).getAmount()));

        } finally {

            start.countDown();
            executor.shutdownNow();
        }
    }
}