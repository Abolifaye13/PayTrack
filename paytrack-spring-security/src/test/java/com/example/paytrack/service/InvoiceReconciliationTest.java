
package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.Organisation;
import com.example.paytrack.repository.InvoiceLineRepository;
import com.example.paytrack.repository.InvoiceRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceReconciliationTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceLineRepository invoiceLineRepository;

    @InjectMocks
    private InvoiceService invoiceService;

    @Test
    void invoiceTotalsReconcileWithLinesTaxAndRetention() {

        // Arrange: create invoice
        Invoice invoice = new Invoice();
        invoice.setOrganisation(new Organisation());
        invoice.setCurrency("INR");
        invoice.setSupplierState("Maharashtra");
        invoice.setCustomerState("Maharashtra");
        invoice.setRetentionPercentage(new BigDecimal("10"));

        // Line 1: 2 * 500 - 100 = 900
        InvoiceLine line1 = new InvoiceLine();
        line1.setQuantity(new BigDecimal("2"));
        line1.setUnitPrice(new BigDecimal("500.00"));
        line1.setDiscount(new BigDecimal("100.00"));
        line1.setGstRate(new BigDecimal("18"));
        line1.setCurrency("INR");

        // Client-provided total should be recalculated by the service
        line1.setLineTotal(BigDecimal.ZERO);

        // Line 2: 1 * 1000 - 0 = 1000
        InvoiceLine line2 = new InvoiceLine();
        line2.setQuantity(new BigDecimal("1"));
        line2.setUnitPrice(new BigDecimal("1000.00"));
        line2.setDiscount(BigDecimal.ZERO);
        line2.setGstRate(new BigDecimal("18"));
        line2.setCurrency("INR");
        line2.setLineTotal(BigDecimal.ZERO);

        List<InvoiceLine> lines = List.of(line1, line2);

        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Invoice savedInvoice = invoiceService.createDraft(invoice, lines);

        // Assert: server recalculates line totals
        assertEquals(
                0,
                new BigDecimal("900.00").compareTo(line1.getLineTotal()));

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(line2.getLineTotal()));

        // Subtotal = 900 + 1000 = 1900
        assertEquals(
                0,
                new BigDecimal("1900.00").compareTo(savedInvoice.getSubtotal()));

        // GST 18% intra-state = 9% CGST + 9% SGST
        // Total GST = 342
        assertEquals(
                0,
                new BigDecimal("342.00").compareTo(savedInvoice.getTaxAmount()));

        // Retention = 10% of subtotal = 190
        assertEquals(
                0,
                new BigDecimal("190.00").compareTo(savedInvoice.getRetainedAmount()));

        // Net payable = subtotal + tax - retention
        // 1900 + 342 - 190 = 2052
        assertEquals(
                0,
                new BigDecimal("2052.00").compareTo(savedInvoice.getTotalAmount()));

        // Reconciliation:
        // Line totals + GST = Net payable + retention
        BigDecimal grossInvoiceAmount = savedInvoice.getSubtotal()
                .add(savedInvoice.getTaxAmount());

        BigDecimal reconciledAmount = savedInvoice.getTotalAmount()
                .add(savedInvoice.getRetainedAmount());

        assertEquals(
                0,
                grossInvoiceAmount.compareTo(reconciledAmount));

        verify(invoiceRepository).save(invoice);
        verify(invoiceLineRepository).saveAll(lines);
    }
}
