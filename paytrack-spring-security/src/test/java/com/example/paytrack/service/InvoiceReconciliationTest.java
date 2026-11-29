package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.InvoiceLineRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.OrganisationRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class InvoiceReconciliationTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private InvoiceLineRepository invoiceLineRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void invoiceTotalsReconcileWithPersistedLinesTaxAndRetention() {

        // Create and persist an organisation
        Organisation organisation = new Organisation();
        organisation.setName("Reconciliation-" + UUID.randomUUID());

        Organisation savedOrganisation =
                organisationRepository.saveAndFlush(organisation);

        // Create invoice
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("REC-" + UUID.randomUUID());
        invoice.setOrganisation(savedOrganisation);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(new BigDecimal("10.00"));

        // Line 1: 2 * 500 - 100 = 900
        InvoiceLine line1 = new InvoiceLine();
        line1.setQuantity(new BigDecimal("2"));
        line1.setUnitPrice(new BigDecimal("500.00"));
        line1.setDiscount(new BigDecimal("100.00"));
        line1.setGstRate(new BigDecimal("18.00"));
        line1.setCurrency("INR");

        // Line 2: 1 * 1000 - 0 = 1000
        InvoiceLine line2 = new InvoiceLine();
        line2.setQuantity(new BigDecimal("1"));
        line2.setUnitPrice(new BigDecimal("1000.00"));
        line2.setDiscount(BigDecimal.ZERO);
        line2.setGstRate(new BigDecimal("18.00"));
        line2.setCurrency("INR");

        List<InvoiceLine> lines = List.of(line1, line2);

        // Service recalculates line totals and invoice amounts
        Invoice createdInvoice = invoiceService.createDraft(invoice, lines);

        assertNotNull(createdInvoice.getId());

        // Flush changes to PostgreSQL, then clear JPA cache
        entityManager.flush();
        entityManager.clear();

        // Reload invoice and lines from database
        Invoice persistedInvoice = invoiceRepository
                .findById(createdInvoice.getId())
                .orElseThrow();

        List<InvoiceLine> persistedLines =
                invoiceLineRepository.findByInvoice_Id(
                        persistedInvoice.getId());

        assertEquals(2, persistedLines.size());

        // Sum the persisted line totals
        BigDecimal persistedLineTotal = persistedLines.stream()
                .map(InvoiceLine::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Expected subtotal = 900 + 1000 = 1900
        assertEquals(
                0,
                new BigDecimal("1900.00")
                        .compareTo(persistedLineTotal));

        assertEquals(
                0,
                persistedLineTotal
                        .compareTo(persistedInvoice.getSubtotal()));

        // GST 18% intra-state = 9% CGST + 9% SGST
        // GST total = 342
        assertEquals(
                0,
                new BigDecimal("342.00")
                        .compareTo(persistedInvoice.getTaxAmount()));

        // Retention = 10% of subtotal = 190
        assertEquals(
                0,
                new BigDecimal("190.00")
                        .compareTo(persistedInvoice.getRetainedAmount()));

        // Net payable = 1900 + 342 - 190 = 2052
        assertEquals(
                0,
                new BigDecimal("2052.00")
                        .compareTo(persistedInvoice.getTotalAmount()));

        // Reconciliation:
        // Persisted line totals + tax = net payable + retention
        BigDecimal grossAmount = persistedLineTotal
                .add(persistedInvoice.getTaxAmount());

        BigDecimal reconciledAmount = persistedInvoice.getTotalAmount()
                .add(persistedInvoice.getRetainedAmount());

        assertEquals(
                0,
                grossAmount.compareTo(reconciledAmount),
                "Invoice should reconcile after being persisted and reloaded");
    }
}