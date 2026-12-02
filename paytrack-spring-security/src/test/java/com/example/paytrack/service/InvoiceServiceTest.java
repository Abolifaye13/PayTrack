package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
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
class InvoiceServiceTest {

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void issuedInvoiceCannotBeUpdatedAndDataRemainsUnchanged() {

        Organisation organisation = new Organisation();
        organisation.setName("Immutability-" + UUID.randomUUID());

        Organisation savedOrganisation =
                organisationRepository.saveAndFlush(organisation);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("IMM-" + UUID.randomUUID());
        invoice.setOrganisation(savedOrganisation);
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(new BigDecimal("10.00"));

        InvoiceLine line = new InvoiceLine();
        line.setQuantity(new BigDecimal("2"));
        line.setUnitPrice(new BigDecimal("500.00"));
        line.setDiscount(BigDecimal.ZERO);
        line.setGstRate(new BigDecimal("18.00"));
        line.setCurrency("INR");

        Invoice createdInvoice =
                invoiceService.createDraft(invoice, List.of(line));

        Long invoiceId = createdInvoice.getId();
        BigDecimal originalAmount = createdInvoice.getTotalAmount();
        String originalInvoiceNumber = createdInvoice.getInvoiceNumber();

        // Issue the invoice before attempting to update it.
        invoiceService.issueInvoice(invoiceId);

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
                originalAmount.compareTo(
                        persistedInvoice.getTotalAmount()));

        assertEquals(
                "ISSUED",
                persistedInvoice.getStatus());
    }
}