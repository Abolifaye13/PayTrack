package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.payment.PaymentMethod;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class CustomerPaymentHoldServiceTest {

    @Autowired private CustomerPaymentHoldService holdService;
    @Autowired private InvoiceService invoiceService;
    @Autowired private PaymentService paymentService;
    @Autowired private CreditNoteService creditNoteService;
    @Autowired private OrganisationRepository organisationRepository;
    @Autowired private CustomerRepository customerRepository;

    private Organisation createOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Hold-Test-" + UUID.randomUUID());
        return organisationRepository.saveAndFlush(organisation);
    }

    private Customer createCustomer(Organisation organisation) {
        Customer customer = new Customer();
        customer.setName("Hold Test Customer");
        customer.setEmail("hold-" + UUID.randomUUID() + "@example.com");
        customer.setOrganisation(organisation);
        return customerRepository.saveAndFlush(customer);
    }

    private Invoice createIssuedInvoice(
            Organisation organisation, Customer customer, LocalDate dueDate) {

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("HOLD-" + UUID.randomUUID());
        invoice.setOrganisation(organisation);
        invoice.setCustomer(customer);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(BigDecimal.ZERO);
        invoice.setDueDate(dueDate);

        InvoiceLine line = new InvoiceLine();
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("1000.00"));
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(BigDecimal.ZERO);
        line.setCurrency("INR");

        Invoice draft = invoiceService.createDraft(invoice, List.of(line));
        return invoiceService.issueInvoice(draft.getId());
    }

    @Test
    void exactly60DaysPastDueDoesNotTriggerHold() {
        Organisation org = createOrganisation();
        Customer customer = createCustomer(org);
        createIssuedInvoice(org, customer, LocalDate.now().minusDays(60));

        assertFalse(holdService.isPaymentHoldActive(
                customer.getId(), org.getId(), LocalDate.now()));
    }

    @Test
    void unpaidInvoice61DaysPastDueTriggersHold() {
        Organisation org = createOrganisation();
        Customer customer = createCustomer(org);
        createIssuedInvoice(org, customer, LocalDate.now().minusDays(61));

        assertTrue(holdService.isPaymentHoldActive(
                customer.getId(), org.getId(), LocalDate.now()));

        assertThrows(IllegalStateException.class,
                () -> holdService.assertCanCreatePayNowLink(
                        customer.getId(), org.getId()));
    }

    @Test
    void fullyAllocatedPaymentClearsOverdueHold() {
        Organisation org = createOrganisation();
        Customer customer = createCustomer(org);
        createIssuedInvoice(org, customer, LocalDate.now().minusDays(61));

        paymentService.createPayment(
                UUID.randomUUID().toString(), customer.getId(), org.getId(),
                new BigDecimal("1000.00"), "INR",
                LocalDate.now(), LocalDate.now(),
                PaymentMethod.BANK_TRANSFER, "HOLD-RELEASE");

        assertFalse(holdService.isPaymentHoldActive(
                customer.getId(), org.getId(), LocalDate.now()));
    }

    @Test
    void partialPaymentDoesNotClearRemainingOverdueHold() {
        Organisation org = createOrganisation();
        Customer customer = createCustomer(org);
        createIssuedInvoice(org, customer, LocalDate.now().minusDays(61));

        paymentService.createPayment(
                UUID.randomUUID().toString(), customer.getId(), org.getId(),
                new BigDecimal("400.00"), "INR",
                LocalDate.now(), LocalDate.now(),
                PaymentMethod.BANK_TRANSFER, "HOLD-PARTIAL");

        assertTrue(holdService.isPaymentHoldActive(
                customer.getId(), org.getId(), LocalDate.now()));
    }

    @Test
    void issuedCreditNoteCanClearOverdueHold() {
        Organisation org = createOrganisation();
        Customer customer = createCustomer(org);
        Invoice invoice = createIssuedInvoice(
                org, customer, LocalDate.now().minusDays(61));

        creditNoteService.createCreditNote(
                invoice.getId(), org.getId(),
                new BigDecimal("1000.00"), "INR", "Full invoice credit");

        assertFalse(holdService.isPaymentHoldActive(
                customer.getId(), org.getId(), LocalDate.now()));
    }
}
