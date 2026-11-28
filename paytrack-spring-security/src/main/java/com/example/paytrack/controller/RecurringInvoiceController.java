
package com.example.paytrack.controller;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplateLine;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;
import com.example.paytrack.service.RecurringInvoiceService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recurring-invoices")
public class RecurringInvoiceController {

    private final AppUserRepository appUserRepository;
    private final RecurringInvoiceTemplateRepository templateRepository;
    private final RecurringInvoiceService recurringInvoiceService;

    public RecurringInvoiceController(
            AppUserRepository appUserRepository,
            RecurringInvoiceTemplateRepository templateRepository,
            RecurringInvoiceService recurringInvoiceService) {

        this.appUserRepository = appUserRepository;
        this.templateRepository = templateRepository;
        this.recurringInvoiceService = recurringInvoiceService;
    }

    private AppUser getAuthenticatedUser(
            Authentication authentication) {

        AppUser user = appUserRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"));

        if (user.getOrganisation() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User is not associated with an organisation");
        }

        return user;
    }

    // Create a recurring invoice template.
    @PostMapping("/templates")
    public ResponseEntity<Map<String, Object>> createTemplate(
            @RequestBody TemplateRequest request,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        if (request.getTemplateName() == null
                || request.getTemplateName().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Template name is required");
        }

        if (request.getIssueDay() == null
                || request.getIssueDay() < 1
                || request.getIssueDay() > 31) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Issue day must be between 1 and 31");
        }

        if (request.getLines() == null
                || request.getLines().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one template line is required");
        }

        RecurringInvoiceTemplate template =
                new RecurringInvoiceTemplate();

        template.setTemplateName(request.getTemplateName());
        template.setIssueDay(request.getIssueDay());
        template.setActive(true);
        template.setRetentionPercentage(
                request.getRetentionPercentage());
        template.setCurrency(request.getCurrency());
        template.setSupplierState(request.getSupplierState());
        template.setCustomerState(request.getCustomerState());

        // Organisation comes from the authenticated user.
        template.setOrganisation(user.getOrganisation());

        List<RecurringInvoiceTemplateLine> templateLines =
                new ArrayList<>();

        for (TemplateLineRequest lineRequest : request.getLines()) {

            if (lineRequest == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Template line cannot be null");
            }

            RecurringInvoiceTemplateLine line =
                    new RecurringInvoiceTemplateLine();

            line.setQuantity(lineRequest.getQuantity());
            line.setUnitPrice(lineRequest.getUnitPrice());
            line.setDiscount(lineRequest.getDiscount());
            line.setGstRate(lineRequest.getGstRate());
            line.setCurrency(lineRequest.getCurrency());

            line.setTemplate(template);
            templateLines.add(line);
        }

        template.setLines(templateLines);

        RecurringInvoiceTemplate savedTemplate =
                templateRepository.save(template);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(templateResponse(savedTemplate));
    }

    // List templates for the logged-in organisation.
    @GetMapping("/templates")
    public ResponseEntity<List<Map<String, Object>>> getTemplates(
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        List<RecurringInvoiceTemplate> templates =
                templateRepository.findByOrganisation_Id(
                        user.getOrganisation().getId());

        List<Map<String, Object>> response = templates.stream()
                .map(this::templateResponse)
                .toList();

        return ResponseEntity.ok(response);
    }

    // Generate an invoice for a selected billing month.
    // Example: billingPeriod=2026-11-01
    @PostMapping("/templates/{templateId}/generate")
    public ResponseEntity<Map<String, Object>> generateInvoice(
            @PathVariable Long templateId,
            @RequestParam java.time.LocalDate billingPeriod,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        Invoice invoice =
                recurringInvoiceService.generateInvoiceForPeriod(
                        templateId,
                        user.getOrganisation().getId(),
                        billingPeriod);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Recurring invoice generated");
        response.put("invoiceId", invoice.getId());
        response.put("invoiceNumber", invoice.getInvoiceNumber());
        response.put("billingPeriod", invoice.getBillingPeriod());
        response.put("subtotal", invoice.getSubtotal());
        response.put("taxAmount", invoice.getTaxAmount());
        response.put("retainedAmount", invoice.getRetainedAmount());
        response.put("totalAmount", invoice.getTotalAmount());
        response.put("currency", invoice.getCurrency());
        response.put("status", invoice.getStatus());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    private Map<String, Object> templateResponse(
            RecurringInvoiceTemplate template) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", template.getId());
        response.put("templateName", template.getTemplateName());
        response.put("issueDay", template.getIssueDay());
        response.put("active", template.getActive());
        response.put("retentionPercentage",
                template.getRetentionPercentage());
        response.put("currency", template.getCurrency());
        response.put("supplierState", template.getSupplierState());
        response.put("customerState", template.getCustomerState());

        List<Map<String, Object>> lines = new ArrayList<>();

        if (template.getLines() != null) {
            for (RecurringInvoiceTemplateLine line
                    : template.getLines()) {

                Map<String, Object> lineResponse =
                        new LinkedHashMap<>();

                lineResponse.put("quantity", line.getQuantity());
                lineResponse.put("unitPrice", line.getUnitPrice());
                lineResponse.put("discount", line.getDiscount());
                lineResponse.put("gstRate", line.getGstRate());
                lineResponse.put("currency", line.getCurrency());

                lines.add(lineResponse);
            }
        }

        response.put("lines", lines);

        return response;
    }

    public static class TemplateRequest {

        private String templateName;
        private Integer issueDay;
        private java.math.BigDecimal retentionPercentage;
        private String currency;
        private String supplierState;
        private String customerState;
        private List<TemplateLineRequest> lines;

        public String getTemplateName() {
            return templateName;
        }

        public void setTemplateName(String templateName) {
            this.templateName = templateName;
        }

        public Integer getIssueDay() {
            return issueDay;
        }

        public void setIssueDay(Integer issueDay) {
            this.issueDay = issueDay;
        }

        public java.math.BigDecimal getRetentionPercentage() {
            return retentionPercentage;
        }

        public void setRetentionPercentage(
                java.math.BigDecimal retentionPercentage) {
            this.retentionPercentage = retentionPercentage;
        }

        public String getCurrency() {
            return currency;
        }

        public void setCurrency(String currency) {
            this.currency = currency;
        }

        public String getSupplierState() {
            return supplierState;
        }

        public void setSupplierState(String supplierState) {
            this.supplierState = supplierState;
        }

        public String getCustomerState() {
            return customerState;
        }

        public void setCustomerState(String customerState) {
            this.customerState = customerState;
        }

        public List<TemplateLineRequest> getLines() {
            return lines;
        }

        public void setLines(List<TemplateLineRequest> lines) {
            this.lines = lines;
        }
    }

    public static class TemplateLineRequest {

        private java.math.BigDecimal quantity;
        private java.math.BigDecimal unitPrice;
        private java.math.BigDecimal discount;
        private java.math.BigDecimal gstRate;
        private String currency;

        public java.math.BigDecimal getQuantity() {
            return quantity;
        }

        public void setQuantity(java.math.BigDecimal quantity) {
            this.quantity = quantity;
        }

        public java.math.BigDecimal getUnitPrice() {
            return unitPrice;
        }

        public void setUnitPrice(java.math.BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        public java.math.BigDecimal getDiscount() {
            return discount;
        }

        public void setDiscount(java.math.BigDecimal discount) {
            this.discount = discount;
        }

        public java.math.BigDecimal getGstRate() {
            return gstRate;
        }

        public void setGstRate(java.math.BigDecimal gstRate) {
            this.gstRate = gstRate;
        }

        public String getCurrency() {
            return currency;
        }

        public void setCurrency(String currency) {
            this.currency = currency;
        }
    }
}
