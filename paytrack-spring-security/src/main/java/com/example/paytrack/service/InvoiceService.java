
package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.milestone.JobMilestone;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentAllocation;
import com.example.paytrack.repository.InvoiceLineRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.JobMilestoneRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;
import com.example.paytrack.repository.payment.PaymentAllocationRepository;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class InvoiceService {

        private final InvoiceRepository invoiceRepository;
        private final InvoiceLineRepository invoiceLineRepository;
        private final InvoiceLineCalculator calculator;
        private final GstCalculator gstCalculator;
        private final JobMilestoneRepository milestoneRepository;
        private final InvoiceNumberSeriesService invoiceNumberSeriesService;
        private final CustomerRepository customerRepository;
        private final PaymentRepository paymentRepository;
        private final PaymentAllocationRepository allocationRepository;

        public InvoiceService(
                        InvoiceRepository invoiceRepository,
                        InvoiceLineRepository invoiceLineRepository,
                        JobMilestoneRepository milestoneRepository,
                        InvoiceNumberSeriesService invoiceNumberSeriesService,
                        CustomerRepository customerRepository,
                        PaymentRepository paymentRepository,
                        PaymentAllocationRepository allocationRepository) {

                this.invoiceRepository = invoiceRepository;
                this.invoiceLineRepository = invoiceLineRepository;
                this.milestoneRepository = milestoneRepository;
                this.invoiceNumberSeriesService = invoiceNumberSeriesService;
                this.customerRepository = customerRepository;
                this.paymentRepository = paymentRepository;
                this.allocationRepository = allocationRepository;
                this.calculator = new InvoiceLineCalculator();
                this.gstCalculator = new GstCalculator();
        }

        @Transactional
        public Invoice issueInvoice(Long invoiceId) {

                Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                                .orElseThrow(() -> new IllegalArgumentException("Invoice not found"));

                if (!"DRAFT".equals(invoice.getStatus())) {
                        throw new IllegalStateException("Only draft invoices can be issued");
                }

                if (invoice.getCustomer() == null || invoice.getCustomer().getId() == null) {
                        throw new IllegalArgumentException("Invoice customer is required");
                }

                if (invoice.getOrganisation() == null || invoice.getOrganisation().getId() == null) {
                        throw new IllegalArgumentException("Invoice organisation is required");
                }

                Customer customer = customerRepository
                                .findByIdAndOrganisation_IdForUpdate(
                                                invoice.getCustomer().getId(),
                                                invoice.getOrganisation().getId())
                                .orElseThrow(() -> new IllegalArgumentException("Customer not found"));

                invoice.setCustomer(customer);

                String invoiceNumber = invoiceNumberSeriesService.generateNextNumber(
                                invoice.getOrganisation().getId());

                invoice.setInvoiceNumber(invoiceNumber);
                invoice.setStatus("ISSUED");

                Invoice issuedInvoice = invoiceRepository.save(invoice);

                applyPrepaidBalance(issuedInvoice);

                return issuedInvoice;
        }

        private void applyPrepaidBalance(Invoice invoice) {

                BigDecimal alreadyAllocated =
                                allocationRepository.getTotalAllocatedForInvoice(
                                                invoice.getId(),
                                                invoice.getOrganisation().getId());

                if (alreadyAllocated == null) {
                        alreadyAllocated = BigDecimal.ZERO;
                }

                BigDecimal outstanding = invoice.getTotalAmount().subtract(alreadyAllocated);

                if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
                        return;
                }

                List<Payment> prepaidPayments = paymentRepository
                                .findByCustomer_IdAndOrganisation_IdAndUnallocatedAmountGreaterThanOrderByValueDateAscIdAsc(
                                                invoice.getCustomer().getId(),
                                                invoice.getOrganisation().getId(),
                                                BigDecimal.ZERO);

                for (Payment payment : prepaidPayments) {

                        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
                                break;
                        }

                        if (!payment.getCurrency().equalsIgnoreCase(invoice.getCurrency())) {
                                continue;
                        }

                        BigDecimal available = payment.getUnallocatedAmount();

                        if (available == null || available.compareTo(BigDecimal.ZERO) <= 0) {
                                continue;
                        }

                        BigDecimal allocationAmount = available.min(outstanding);

                        PaymentAllocation allocation = new PaymentAllocation();
                        allocation.setPayment(payment);
                        allocation.setInvoice(invoice);
                        allocation.setAmount(allocationAmount);

                        allocationRepository.save(allocation);

                        payment.setUnallocatedAmount(available.subtract(allocationAmount));
                        paymentRepository.save(payment);

                        outstanding = outstanding.subtract(allocationAmount);
                }
        }

        @Transactional
        public Invoice updateDraft(
                        Long invoiceId,
                        Invoice updatedInvoice,
                        List<InvoiceLine> updatedLines) {

                Invoice existingInvoice = invoiceRepository.findByIdForUpdate(invoiceId)
                                .orElseThrow(() -> new IllegalArgumentException("Invoice not found"));

                if (!"DRAFT".equalsIgnoreCase(existingInvoice.getStatus())) {
                        throw new IllegalStateException(
                                        "Only draft invoices can be updated");
                }

                if (updatedInvoice == null) {
                        throw new IllegalArgumentException(
                                        "Invoice details are required");
                }

                existingInvoice.setCurrency(
                                updatedInvoice.getCurrency());

                existingInvoice.setSupplierState(
                                updatedInvoice.getSupplierState());

                existingInvoice.setCustomerState(
                                updatedInvoice.getCustomerState());

                existingInvoice.setRetentionPercentage(
                                updatedInvoice.getRetentionPercentage());

                existingInvoice.setRecurringTemplateId(
                                updatedInvoice.getRecurringTemplateId());

                existingInvoice.setBillingPeriod(
                                updatedInvoice.getBillingPeriod());

                // createDraft will validate and resolve the milestone.
                existingInvoice.setMilestone(
                                updatedInvoice.getMilestone());

                // Delete old invoice lines before adding updated lines.
                List<InvoiceLine> existingLines = invoiceLineRepository.findByInvoice_Id(invoiceId);

                invoiceLineRepository.deleteAll(existingLines);

                // Recalculate invoice values and save updated lines.
                return calculateAndSaveDraft(existingInvoice, updatedLines);
        }

        @Transactional
        public Invoice createDraft(
                        Invoice invoice,
                        List<InvoiceLine> lines) {

                if (invoice == null) {
                        throw new IllegalArgumentException(
                                        "Invoice details are required");
                }

                if (invoice.getId() != null) {
                        throw new IllegalArgumentException(
                                        "A new invoice cannot contain an existing ID");
                }

                invoice.setInvoiceNumber(
                                "DRAFT-" + UUID.randomUUID());

                return calculateAndSaveDraft(invoice, lines);
        }

        private Invoice calculateAndSaveDraft(
                        Invoice invoice,
                        List<InvoiceLine> lines) {

                if (invoice == null) {
                        throw new IllegalArgumentException(
                                        "Invoice details are required");
                }

                if (lines == null || lines.isEmpty()) {
                        throw new IllegalArgumentException(
                                        "At least one invoice line is required");
                }

                if (invoice.getOrganisation() == null
                                || invoice.getOrganisation().getId() == null) {
                        throw new IllegalArgumentException(
                                        "Organisation is required");
                }

                BigDecimal retentionPercentage = invoice.getRetentionPercentage();

                if (retentionPercentage == null
                                || retentionPercentage.compareTo(BigDecimal.ZERO) < 0
                                || retentionPercentage.compareTo(
                                                new BigDecimal("100")) > 0) {

                        throw new IllegalArgumentException(
                                        "Retention percentage must be between 0 and 100");
                }

                // Validate milestone, if invoice is linked to one.
                if (invoice.getMilestone() != null) {

                        Long milestoneId = invoice.getMilestone().getId();

                        if (milestoneId == null) {
                                throw new IllegalArgumentException(
                                                "Valid milestone ID is required");
                        }

                        JobMilestone milestone = milestoneRepository
                                        .findById(milestoneId)
                                        .orElseThrow(() -> new IllegalArgumentException(
                                                        "Milestone not found"));

                        if (!milestone.getOrganisation().getId().equals(
                                        invoice.getOrganisation().getId())) {

                                throw new IllegalArgumentException(
                                                "Milestone does not belong to this organisation");
                        }

                        if (!"PENDING".equals(milestone.getStatus())) {
                                throw new IllegalArgumentException(
                                                "Invoice can only be linked to a pending milestone");
                        }

                        invoice.setMilestone(milestone);
                }

                String invoiceCurrency = invoice.getCurrency();

                if (invoiceCurrency == null
                                || invoiceCurrency.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Invoice currency is required");
                }

                String supplierState = invoice.getSupplierState();
                String customerState = invoice.getCustomerState();

                if (supplierState == null || supplierState.isBlank()
                                || customerState == null || customerState.isBlank()) {

                        throw new IllegalArgumentException(
                                        "Supplier and customer states are required");
                }

                boolean sameState = supplierState.trim()
                                .equalsIgnoreCase(customerState.trim());

                BigDecimal subtotal = BigDecimal.ZERO;
                BigDecimal cgstAmount = BigDecimal.ZERO;
                BigDecimal sgstAmount = BigDecimal.ZERO;
                BigDecimal igstAmount = BigDecimal.ZERO;

                for (InvoiceLine line : lines) {

                        if (line == null) {
                                throw new IllegalArgumentException(
                                                "Invoice line cannot be null");
                        }

                        if (line.getId() != null) {
                                throw new IllegalArgumentException(
                                                "Invoice lines must not contain existing IDs");
                        }

                        BigDecimal quantity = line.getQuantity();
                        BigDecimal unitPrice = line.getUnitPrice();
                        BigDecimal discount = line.getDiscount();
                        BigDecimal gstRate = line.getGstRate();

                        if (quantity == null
                                        || quantity.compareTo(BigDecimal.ZERO) <= 0) {

                                throw new IllegalArgumentException(
                                                "Quantity must be greater than zero");
                        }

                        if (unitPrice == null
                                        || unitPrice.compareTo(BigDecimal.ZERO) < 0) {

                                throw new IllegalArgumentException(
                                                "Unit price cannot be negative");
                        }

                        if (discount == null
                                        || discount.compareTo(BigDecimal.ZERO) < 0) {

                                throw new IllegalArgumentException(
                                                "Discount cannot be negative");
                        }

                        if (gstRate == null
                                        || gstRate.compareTo(BigDecimal.ZERO) < 0
                                        || gstRate.compareTo(
                                                        new BigDecimal("100")) > 0) {

                                throw new IllegalArgumentException(
                                                "GST rate must be between 0 and 100");
                        }

                        if (line.getCurrency() == null
                                        || !invoiceCurrency.equalsIgnoreCase(
                                                        line.getCurrency())) {

                                throw new IllegalArgumentException(
                                                "Invoice line currency must match invoice currency");
                        }

                        BigDecimal grossAmount = quantity.multiply(unitPrice);

                        if (discount.compareTo(grossAmount) > 0) {
                                throw new IllegalArgumentException(
                                                "Discount cannot exceed line amount");
                        }

                        // Recalculate line total on the server.
                        // Ignore any total sent by the client.
                        BigDecimal lineTotal = calculator.calculateLineTotal(
                                        quantity,
                                        unitPrice,
                                        discount);

                        lineTotal = lineTotal.setScale(
                                        2, RoundingMode.HALF_UP);

                        line.setLineTotal(lineTotal);
                        line.setInvoice(invoice);

                        subtotal = subtotal.add(lineTotal);

                        // Calculate GST separately for each invoice line.
                        GstCalculator.TaxResult tax = gstCalculator.calculate(
                                        lineTotal,
                                        gstRate,
                                        sameState);

                        cgstAmount = cgstAmount.add(tax.cgst());
                        sgstAmount = sgstAmount.add(tax.sgst());
                        igstAmount = igstAmount.add(tax.igst());
                }

                subtotal = subtotal.setScale(
                                2, RoundingMode.HALF_UP);

                cgstAmount = cgstAmount.setScale(
                                2, RoundingMode.HALF_UP);

                sgstAmount = sgstAmount.setScale(
                                2, RoundingMode.HALF_UP);

                igstAmount = igstAmount.setScale(
                                2, RoundingMode.HALF_UP);

                BigDecimal taxAmount = cgstAmount
                                .add(sgstAmount)
                                .add(igstAmount)
                                .setScale(2, RoundingMode.HALF_UP);

                // Retention is calculated on subtotal before GST.
                BigDecimal retainedAmount = subtotal
                                .multiply(retentionPercentage)
                                .divide(
                                                new BigDecimal("100"),
                                                2,
                                                RoundingMode.HALF_UP);

                // Amount payable = subtotal + GST - retention.
                BigDecimal totalAmount = subtotal
                                .add(taxAmount)
                                .subtract(retainedAmount)
                                .setScale(2, RoundingMode.HALF_UP);

                invoice.setSubtotal(subtotal);
                invoice.setCgstAmount(cgstAmount);
                invoice.setSgstAmount(sgstAmount);
                invoice.setIgstAmount(igstAmount);
                invoice.setTaxAmount(taxAmount);
                invoice.setRetainedAmount(retainedAmount);
                invoice.setReleasedAmount(BigDecimal.ZERO);
                invoice.setTotalAmount(totalAmount);
                invoice.setStatus("DRAFT");

                // Save invoice first.
                Invoice savedInvoice = invoiceRepository.save(invoice);

                // Save invoice lines with recalculated totals.
                for (InvoiceLine line : lines) {
                        line.setInvoice(savedInvoice);
                }

                invoiceLineRepository.saveAll(lines);

                return savedInvoice;
        }
}
