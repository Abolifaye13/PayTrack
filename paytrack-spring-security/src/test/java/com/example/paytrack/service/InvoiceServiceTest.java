package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentAllocation;
import com.example.paytrack.entity.payment.PaymentMethod;

import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;
import com.example.paytrack.repository.payment.PaymentAllocationRepository;

import jakarta.persistence.EntityManager;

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
class InvoiceServiceTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAllocationRepository allocationRepository;

    @Autowired
    private EntityManager entityManager;

    private Customer createCustomer(Organisation organisation) {
        Customer customer = new Customer();
        customer.setName("Test Customer");
        customer.setEmail("customer-" + UUID.randomUUID() + "@test.com");
        customer.setOrganisation(organisation);
        return customerRepository.saveAndFlush(customer);
    }

    private InvoiceLine createLine() {
        InvoiceLine line = new InvoiceLine();
        line.setQuantity(new BigDecimal("2"));
        line.setUnitPrice(new BigDecimal("500.00"));
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(BigDecimal.ZERO);
        line.setCurrency("INR");
        return line;
    }

    private Invoice createDraftInvoice(
            Organisation organisation,
            Customer customer) {

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-" + UUID.randomUUID());
        invoice.setOrganisation(organisation);
        invoice.setCustomer(customer);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(BigDecimal.ZERO);

        return invoiceService.createDraft(
                invoice,
                List.of(createLine()));
    }

    @Test
    void issuedInvoiceCannotBeUpdatedAndDataRemainsUnchanged() {

        Organisation organisation = new Organisation();
        organisation.setName("Immutability-" + UUID.randomUUID());

        Organisation savedOrganisation =
                organisationRepository.saveAndFlush(organisation);

        Customer customer = createCustomer(savedOrganisation);

        Invoice createdInvoice =
                createDraftInvoice(savedOrganisation, customer);

        Long invoiceId = createdInvoice.getId();
        BigDecimal originalAmount = createdInvoice.getTotalAmount();

        // Issue the invoice before capturing its generated invoice number.
        Invoice issuedInvoice = invoiceService.issueInvoice(invoiceId);
        String originalInvoiceNumber = issuedInvoice.getInvoiceNumber();

        Invoice changedInvoice = new Invoice();
        changedInvoice.setInvoiceNumber("CHANGED-INVOICE");
        changedInvoice.setCurrency("INR");
        changedInvoice.setSupplierState("Maharashtra");
        changedInvoice.setCustomerState("Maharashtra");
        changedInvoice.setRetentionPercentage(new BigDecimal("10.00"));

        InvoiceLine changedLine = new InvoiceLine();
        changedLine.setQuantity(new BigDecimal("5"));
        changedLine.setUnitPrice(new BigDecimal("900.00"));
        changedLine.setDiscount(BigDecimal.ZERO);
        changedLine.setGstRate(new BigDecimal("18.00"));
        changedLine.setCurrency("INR");

        assertThrows(
                IllegalStateException.class,
                () -> invoiceService.updateDraft(
                        invoiceId,
                        changedInvoice,
                        List.of(changedLine))
        );

        entityManager.flush();
        entityManager.clear();

        Invoice persistedInvoice = invoiceRepository
                .findById(invoiceId)
                .orElseThrow();

        assertEquals(
                originalInvoiceNumber,
                persistedInvoice.getInvoiceNumber());

        assertEquals(
                0,
                originalAmount.compareTo(persistedInvoice.getTotalAmount()));

        assertEquals("ISSUED", persistedInvoice.getStatus());
    }

    @Test
    void prepaidBalanceIsAutomaticallyAppliedWhenInvoiceIsIssued() {

        Organisation organisation = new Organisation();
        organisation.setName("Prepaid-" + UUID.randomUUID());

        Organisation savedOrganisation =
                organisationRepository.saveAndFlush(organisation);

        Customer customer = createCustomer(savedOrganisation);

        // Record advance payment before creating the invoice.
        Payment payment = paymentService.createPayment(
                UUID.randomUUID().toString(),
                customer.getId(),
                savedOrganisation.getId(),
                new BigDecimal("500.00"),
                "INR",
                LocalDate.now(),
                LocalDate.now(),
                PaymentMethod.BANK_TRANSFER,
                "ADVANCE-TEST-001"
        );

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        payment.getUnallocatedAmount()));

        Invoice invoice =
                createDraftInvoice(savedOrganisation, customer);

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(
                        invoice.getTotalAmount()));

        // Issue invoice and automatically consume prepaid balance.
        invoiceService.issueInvoice(invoice.getId());

        entityManager.flush();
        entityManager.clear();

        Payment persistedPayment =
                paymentRepository.findById(payment.getId())
                        .orElseThrow();

        List<PaymentAllocation> allocations =
                allocationRepository.findByInvoice_Id(invoice.getId());

        assertEquals(1, allocations.size());

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        allocations.get(0).getAmount()));

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        persistedPayment.getUnallocatedAmount()));

        BigDecimal totalAllocated =
                allocationRepository.getTotalAllocatedForInvoice(
                        invoice.getId(),
                        savedOrganisation.getId());

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(totalAllocated));

        assertTrue(
                persistedPayment.getUnallocatedAmount()
                        .compareTo(BigDecimal.ZERO) >= 0);
    }
}