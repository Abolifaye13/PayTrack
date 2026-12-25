package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplateLine;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class RecurringInvoiceService {

        private final RecurringInvoiceTemplateRepository templateRepository;
        private final InvoiceRepository invoiceRepository;
        private final InvoiceService invoiceService;

        public RecurringInvoiceService(
                        RecurringInvoiceTemplateRepository templateRepository,
                        InvoiceRepository invoiceRepository,
                        InvoiceService invoiceService) {
                this.templateRepository = templateRepository;
                this.invoiceRepository = invoiceRepository;
                this.invoiceService = invoiceService;
        }

        @Transactional
        public Invoice generateInvoiceForPeriod(
                        Long templateId,
                        Long organisationId,
                        LocalDate billingPeriod) {
                if (templateId == null || organisationId == null || billingPeriod == null) {
                        throw new IllegalArgumentException(
                                        "Template, organisation and billing period are required");
                }

                if (billingPeriod.getDayOfMonth() != 1) {
                        throw new IllegalArgumentException(
                                        "Billing period must be the first day of a month");
                }

                RecurringInvoiceTemplate template = templateRepository.findByIdAndOrganisation_Id(
                                templateId,
                                organisationId).orElseThrow(() -> new IllegalArgumentException("Template not found"));

                if (!template.getActive()) {
                        throw new IllegalStateException("Recurring template is inactive");
                }

                if (template.getLines() == null || template.getLines().isEmpty()) {
                        throw new IllegalStateException("Template has no invoice lines");
                }

                if (invoiceRepository.existsByRecurringTemplateIdAndBillingPeriod(
                                templateId,
                                billingPeriod)) {
                        throw new IllegalStateException(
                                        "Invoice already generated for this billing period");
                }

                Invoice invoice = new Invoice();

                invoice.setOrganisation(template.getOrganisation());
                invoice.setRetentionPercentage(template.getRetentionPercentage());
                invoice.setCurrency(template.getCurrency());
                invoice.setSupplierState(template.getSupplierState());
                invoice.setCustomerState(template.getCustomerState());
                invoice.setRecurringTemplateId(templateId);
                invoice.setBillingPeriod(billingPeriod);

                List<InvoiceLine> invoiceLines = new ArrayList<>();

                for (RecurringInvoiceTemplateLine templateLine : template.getLines()) {
                        InvoiceLine line = new InvoiceLine();

                        line.setQuantity(templateLine.getQuantity());
                        line.setUnitPrice(templateLine.getUnitPrice());
                        line.setDiscount(templateLine.getDiscount());
                        line.setGstRate(templateLine.getGstRate());
                        line.setCurrency(templateLine.getCurrency());

                        invoiceLines.add(line);
                }

                Invoice draftInvoice = invoiceService.createDraft(invoice, invoiceLines);

                return invoiceService.issueInvoice(draftInvoice.getId());
        }
}