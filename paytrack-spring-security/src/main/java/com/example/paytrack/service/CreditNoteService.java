package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.CreditNote;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.repository.CreditNoteRepository;
import com.example.paytrack.repository.InvoiceRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class CreditNoteService {

        private final CreditNoteRepository creditNoteRepository;
        private final InvoiceRepository invoiceRepository;

        public CreditNoteService(
                        CreditNoteRepository creditNoteRepository,
                        InvoiceRepository invoiceRepository) {

                this.creditNoteRepository = creditNoteRepository;
                this.invoiceRepository = invoiceRepository;
        }

        @Transactional
        public CreditNote createCreditNote(
                        Long invoiceId,
                        Long organisationId,
                        BigDecimal amount,
                        String currency,
                        String reason) {

                if (invoiceId == null || organisationId == null) {
                        throw new IllegalArgumentException(
                                        "Invoice ID and organisation ID are required");
                }

                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException(
                                        "Credit note amount must be greater than zero");
                }

                if (currency == null || currency.isBlank()) {
                        throw new IllegalArgumentException(
                                        "Credit note currency is required");
                }

                Invoice invoice = invoiceRepository
                                .findTenantInvoiceForUpdate(invoiceId, organisationId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Invoice not found"));

                if (!"ISSUED".equalsIgnoreCase(invoice.getStatus())) {
                        throw new IllegalStateException(
                                        "Credit note can only be created for an issued invoice");
                }

                if (!currency.equalsIgnoreCase(invoice.getCurrency())) {
                        throw new IllegalArgumentException(
                                        "Credit note currency must match invoice currency");
                }

                BigDecimal invoiceTotal = invoice.getTotalAmount();

                if (invoiceTotal == null || invoiceTotal.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalStateException(
                                        "Invoice total amount is invalid");
                }

                List<CreditNote> existingCreditNotes = creditNoteRepository.findAllByInvoice_IdAndOrganisation_Id(
                                invoiceId,
                                organisationId);

                BigDecimal alreadyCredited = existingCreditNotes.stream()
                                .map(CreditNote::getAmount)
                                .filter(value -> value != null)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                BigDecimal totalAfterCredit = alreadyCredited.add(amount);

                if (totalAfterCredit.compareTo(invoiceTotal) > 0) {
                        throw new IllegalArgumentException(
                                        "Total credit notes cannot exceed invoice total");
                }

                CreditNote creditNote = new CreditNote();

                creditNote.setCreditNoteNumber(
                                "CN-" + invoiceId + "-"
                                                + UUID.randomUUID().toString().substring(0, 8)
                                                                .toUpperCase());

                creditNote.setInvoice(invoice);
                creditNote.setOrganisation(invoice.getOrganisation());
                creditNote.setAmount(amount);
                creditNote.setCurrency(invoice.getCurrency());
                creditNote.setReason(reason);
                creditNote.setStatus("ISSUED");

                return creditNoteRepository.save(creditNote);
        }

        @Transactional(readOnly = true)
        public List<CreditNote> getCreditNotesForInvoice(
                        Long invoiceId,
                        Long organisationId) {

                // Verify invoice belongs to this organisation.
                invoiceRepository
                                .findByIdAndOrganisation_Id(invoiceId, organisationId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Invoice not found"));

                return creditNoteRepository
                                .findAllByInvoice_IdAndOrganisation_Id(
                                                invoiceId,
                                                organisationId);
        }
}