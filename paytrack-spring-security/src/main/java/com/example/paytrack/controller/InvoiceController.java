
package com.example.paytrack.controller;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.invoice.CreditNote;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.service.CreditNoteService;
import com.example.paytrack.service.InvoiceService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final CreditNoteService creditNoteService;
    private final AppUserRepository appUserRepository;
    private final InvoiceRepository invoiceRepository;

    public InvoiceController(
            InvoiceService invoiceService,
            CreditNoteService creditNoteService,
            AppUserRepository appUserRepository,
            InvoiceRepository invoiceRepository) {

        this.invoiceService = invoiceService;
        this.creditNoteService = creditNoteService;
        this.appUserRepository = appUserRepository;
        this.invoiceRepository = invoiceRepository;
    }

    /**
     * Create a draft invoice for the authenticated user's organisation.
     */
    @PostMapping("/draft")
    public ResponseEntity<Invoice> createDraft(
            @RequestBody InvoiceDraftRequest request,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        if (request == null || request.getInvoice() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invoice details are required");
        }

        Invoice invoice = request.getInvoice();
        invoice.setOrganisation(user.getOrganisation());

        Invoice savedInvoice = invoiceService.createDraft(
                invoice,
                request.getLines());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedInvoice);
    }

    /**
     * List invoices belonging to the authenticated user's organisation.
     */
    @GetMapping
    public ResponseEntity<?> getInvoices(
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        List<Invoice> invoices =
                invoiceRepository.findByOrganisation_Id(
                        user.getOrganisation().getId());

        List<Map<String, Object>> response = invoices.stream()
                .map(invoice -> Map.<String, Object>ofEntries(
                        Map.entry("id", invoice.getId()),
                        Map.entry("invoiceNumber", invoice.getInvoiceNumber()),
                        Map.entry("subtotal", invoice.getSubtotal()),
                        Map.entry("retentionPercentage",
                                invoice.getRetentionPercentage()),
                        Map.entry("retainedAmount",
                                invoice.getRetainedAmount()),
                        Map.entry("releasedAmount",
                                invoice.getReleasedAmount()),
                        Map.entry("remainingHeldAmount",
                                invoice.getRemainingHeldAmount()),
                        Map.entry("totalAmount",
                                invoice.getTotalAmount()),
                        Map.entry("currency", invoice.getCurrency()),
                        Map.entry("status", invoice.getStatus()),
                        Map.entry("milestoneId",
                                invoice.getMilestone() == null
                                        ? "Not linked"
                                        : invoice.getMilestone().getId())
                ))
                .toList();

        return ResponseEntity.ok(response);
    }

    /**
     * Get an invoice only if it belongs to the authenticated user's
     * organisation.
     */
    @GetMapping("/{invoiceId}")
    public ResponseEntity<Invoice> getInvoiceById(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        Invoice invoice = findTenantInvoice(
                invoiceId,
                authentication);

        return ResponseEntity.ok(invoice);
    }

    /**
     * Issue a draft invoice.
     * POST /api/invoices/{invoiceId}/issue
     */
    @PostMapping("/{invoiceId}/issue")
    public ResponseEntity<Invoice> issueInvoice(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        findTenantInvoice(invoiceId, authentication);

        try {
            Invoice issuedInvoice =
                    invoiceService.issueInvoice(invoiceId);

            return ResponseEntity.ok(issuedInvoice);

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage());
        }
    }

    /**
     * Update a draft invoice.
     * Issued invoices cannot be modified.
     * PUT /api/invoices/{invoiceId}
     */
    @PutMapping("/{invoiceId}")
    public ResponseEntity<Invoice> updateInvoice(
            @PathVariable Long invoiceId,
            @RequestBody InvoiceDraftRequest request,
            Authentication authentication) {

        Invoice existingInvoice = findTenantInvoice(
                invoiceId,
                authentication);

        if ("ISSUED".equalsIgnoreCase(
                existingInvoice.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Issued invoices cannot be modified");
        }

        if (request == null || request.getInvoice() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Updated invoice details are required");
        }

        try {
            Invoice updatedInvoice =
                    invoiceService.updateDraft(
                            invoiceId,
                            request.getInvoice(),
                            request.getLines());

            return ResponseEntity.ok(updatedInvoice);

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage());
        }
    }

    /**
     * Create a credit note linked to an issued invoice.
     * POST /api/invoices/{invoiceId}/credit-notes
     */
    @PostMapping("/{invoiceId}/credit-notes")
    public ResponseEntity<CreditNoteResponse> createCreditNote(
            @PathVariable Long invoiceId,
            @RequestBody CreditNoteRequest request,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        if (request == null || request.getAmount() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Credit note amount is required");
        }

        try {
            CreditNote creditNote =
                    creditNoteService.createCreditNote(
                            invoiceId,
                            user.getOrganisation().getId(),
                            request.getAmount(),
                            request.getCurrency(),
                            request.getReason());

            CreditNoteResponse response =
                    new CreditNoteResponse(
                            creditNote.getId(),
                            creditNote.getCreditNoteNumber(),
                            creditNote.getInvoiceId(),
                            creditNote.getAmount(),
                            creditNote.getCurrency(),
                            creditNote.getReason(),
                            creditNote.getStatus());

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(response);

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage());

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage());
        }
    }

    /**
     * Get credit notes linked to an invoice.
     * GET /api/invoices/{invoiceId}/credit-notes
     */
    @GetMapping("/{invoiceId}/credit-notes")
    public ResponseEntity<List<CreditNoteResponse>> getCreditNotes(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        try {
            List<CreditNote> creditNotes =
                    creditNoteService.getCreditNotesForInvoice(
                            invoiceId,
                            user.getOrganisation().getId());

            List<CreditNoteResponse> response =
                    creditNotes.stream()
                            .map(creditNote ->
                                    new CreditNoteResponse(
                                            creditNote.getId(),
                                            creditNote.getCreditNoteNumber(),
                                            creditNote.getInvoiceId(),
                                            creditNote.getAmount(),
                                            creditNote.getCurrency(),
                                            creditNote.getReason(),
                                            creditNote.getStatus()))
                            .toList();

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage());
        }
    }

    /**
     * Resolve authenticated user and verify organisation exists.
     */
    private AppUser getAuthenticatedUser(
            Authentication authentication) {

        AppUser user = appUserRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"));

        if (user.getOrganisation() == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Organisation not found");
        }

        return user;
    }

    /**
     * Tenant-safe invoice lookup.
     * Another organisation's invoice is treated as not found.
     */
    private Invoice findTenantInvoice(
            Long invoiceId,
            Authentication authentication) {

        AppUser user = getAuthenticatedUser(authentication);

        return invoiceRepository
                .findByIdAndOrganisation_Id(
                        invoiceId,
                        user.getOrganisation().getId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Invoice not found"));
    }

    public static class InvoiceDraftRequest {

        private Invoice invoice;
        private List<InvoiceLine> lines;

        public Invoice getInvoice() {
            return invoice;
        }

        public void setInvoice(Invoice invoice) {
            this.invoice = invoice;
        }

        public List<InvoiceLine> getLines() {
            return lines;
        }

        public void setLines(List<InvoiceLine> lines) {
            this.lines = lines;
        }
    }

    public static class CreditNoteRequest {

        private BigDecimal amount;
        private String currency;
        private String reason;

        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public String getCurrency() {
            return currency;
        }

        public void setCurrency(String currency) {
            this.currency = currency;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }

    public static class CreditNoteResponse {

        private final Long id;
        private final String creditNoteNumber;
        private final Long invoiceId;
        private final BigDecimal amount;
        private final String currency;
        private final String reason;
        private final String status;

        public CreditNoteResponse(
                Long id,
                String creditNoteNumber,
                Long invoiceId,
                BigDecimal amount,
                String currency,
                String reason,
                String status) {

            this.id = id;
            this.creditNoteNumber = creditNoteNumber;
            this.invoiceId = invoiceId;
            this.amount = amount;
            this.currency = currency;
            this.reason = reason;
            this.status = status;
        }

        public Long getId() {
            return id;
        }

        public String getCreditNoteNumber() {
            return creditNoteNumber;
        }

        public Long getInvoiceId() {
            return invoiceId;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public String getCurrency() {
            return currency;
        }

        public String getReason() {
            return reason;
        }

        public String getStatus() {
            return status;
        }
    }
}
