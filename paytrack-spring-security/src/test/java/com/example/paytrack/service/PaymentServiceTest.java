
package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentAllocation;
import com.example.paytrack.entity.payment.PaymentMethod;

import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;
import com.example.paytrack.repository.payment.PaymentAllocationRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PaymentServiceTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAllocationRepository allocationRepository;

    private Organisation createOrganisation() {
        Organisation organisation = new Organisation();
        organisation.setName("Payment-Test-" + UUID.randomUUID());
        return organisationRepository.saveAndFlush(organisation);
    }

    private Customer createCustomer(Organisation organisation) {
        Customer customer = new Customer();
        customer.setName("Test Customer");
        customer.setEmail("test-" + UUID.randomUUID() + "@example.com");
        customer.setOrganisation(organisation);
        return customerRepository.saveAndFlush(customer);
    }

    private Invoice createAndIssueInvoice(
            Organisation organisation,
            Customer customer,
            String invoiceNumber,
            BigDecimal amount,
            LocalDate dueDate) {

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setOrganisation(organisation);
        invoice.setCustomer(customer);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(BigDecimal.ZERO);
        invoice.setDueDate(dueDate);

        InvoiceLine line = new InvoiceLine();
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(amount);
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(BigDecimal.ZERO);
        line.setCurrency("INR");

        Invoice savedInvoice = invoiceService.createDraft(
                invoice, List.of(line));

        return invoiceService.issueInvoice(savedInvoice.getId());
    }

    @Test
    void repeatedGatewayEventCreatesOnlyOnePayment() {

        Organisation organisation = createOrganisation();
        Customer customer = createCustomer(organisation);

        String gatewayEventId = "evt-" + UUID.randomUUID();

        Payment firstPayment = null;

        for (int i = 0; i < 5; i++) {

            Payment payment = paymentService.processGatewayEvent(
                    gatewayEventId,
                    customer.getId(),
                    organisation.getId(),
                    new BigDecimal("1500.00"),
                    "INR",
                    LocalDate.now(),
                    "Repeated gateway event test"
            );

            if (firstPayment == null) {
                firstPayment = payment;
            } else {
                assertEquals(
                        firstPayment.getId(),
                        payment.getId(),
                        "Repeated event must return the same payment"
                );
            }
        }

        long paymentCount = paymentRepository.findAll()
                .stream()
                .filter(payment ->
                        gatewayEventId.equals(payment.getGatewayEventId()))
                .count();

        assertEquals(1, paymentCount);
    }

    @Test
    void paymentAllocatesOldestInvoiceFirstAndSupportsPartialPayment() {

        Organisation organisation = createOrganisation();
        Customer customer = createCustomer(organisation);

        LocalDate today = LocalDate.now();

        Invoice oldestInvoice = createAndIssueInvoice(
                organisation,
                customer,
                "FIFO-OLD-" + UUID.randomUUID(),
                new BigDecimal("600.00"),
                today.minusDays(20)
        );

        Invoice newerInvoice = createAndIssueInvoice(
                organisation,
                customer,
                "FIFO-NEW-" + UUID.randomUUID(),
                new BigDecimal("600.00"),
                today.minusDays(10)
        );

        Payment payment = paymentService.createPayment(
                UUID.randomUUID().toString(),
                customer.getId(),
                organisation.getId(),
                new BigDecimal("800.00"),
                "INR",
                today,
                today,
                PaymentMethod.BANK_TRANSFER,
                "FIFO-REFERENCE-001"
        );

        List<PaymentAllocation> oldestAllocations =
                allocationRepository.findByInvoice_Id(oldestInvoice.getId());

        List<PaymentAllocation> newerAllocations =
                allocationRepository.findByInvoice_Id(newerInvoice.getId());

        assertEquals(1, oldestAllocations.size());
        assertEquals(1, newerAllocations.size());

        assertEquals(
                0,
                new BigDecimal("600.00").compareTo(
                        oldestAllocations.get(0).getAmount())
        );

        assertEquals(
                0,
                new BigDecimal("200.00").compareTo(
                        newerAllocations.get(0).getAmount())
        );

        Payment persistedPayment =
                paymentRepository.findById(payment.getId())
                        .orElseThrow();

        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(
                        persistedPayment.getUnallocatedAmount())
        );

        assertTrue(
                persistedPayment.getUnallocatedAmount()
                        .compareTo(BigDecimal.ZERO) >= 0
        );
    }

    @Test
    void excessPaymentRemainsAsCustomerPrepaidBalance() {

        Organisation organisation = createOrganisation();
        Customer customer = createCustomer(organisation);

        Invoice invoice = createAndIssueInvoice(
                organisation,
                customer,
                "EXCESS-" + UUID.randomUUID(),
                new BigDecimal("500.00"),
                LocalDate.now()
        );

        Payment payment = paymentService.createPayment(
                UUID.randomUUID().toString(),
                customer.getId(),
                organisation.getId(),
                new BigDecimal("800.00"),
                "INR",
                LocalDate.now(),
                LocalDate.now(),
                PaymentMethod.CHEQUE,
                "CHEQUE-REF-001"
        );

        Payment persistedPayment = paymentRepository
                .findById(payment.getId())
                .orElseThrow();

        List<PaymentAllocation> allocations =
                allocationRepository.findByInvoice_Id(invoice.getId());

        assertEquals(1, allocations.size());

        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        allocations.get(0).getAmount())
        );

        assertEquals(
                0,
                new BigDecimal("300.00").compareTo(
                        persistedPayment.getUnallocatedAmount())
        );

        assertTrue(
                persistedPayment.getUnallocatedAmount()
                        .compareTo(BigDecimal.ZERO) >= 0
        );
    }
}
