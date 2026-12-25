package com.example.paytrack.service;

import com.example.paytrack.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class CustomerPaymentHoldService {

    private static final int HOLD_DAYS = 60;
    private final InvoiceRepository invoiceRepository;

    public CustomerPaymentHoldService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public boolean isPaymentHoldActive(Long customerId, Long organisationId) {
        return isPaymentHoldActive(customerId, organisationId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public boolean isPaymentHoldActive(
            Long customerId, Long organisationId, LocalDate today) {

        if (customerId == null || organisationId == null || today == null) {
            throw new IllegalArgumentException(
                    "Customer, organisation and date are required");
        }

        return !invoiceRepository.findOverdueUnpaidInvoices(
                customerId, organisationId, today.minusDays(HOLD_DAYS)).isEmpty();
    }

    @Transactional(readOnly = true)
    public void assertCanCreatePayNowLink(Long customerId, Long organisationId) {
        if (isPaymentHoldActive(customerId, organisationId)) {
            throw new IllegalStateException(
                    "Customer is on payment hold: an invoice is more than 60 days past due. Allocate a payment before creating a new Pay-Now link.");
        }
    }
}
