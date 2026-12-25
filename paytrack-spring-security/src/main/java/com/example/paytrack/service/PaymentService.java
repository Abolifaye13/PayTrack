
package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.entity.payment.PaymentAllocation;
import com.example.paytrack.entity.payment.PaymentMethod;

import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;
import com.example.paytrack.repository.payment.PaymentAllocationRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final CustomerRepository customerRepository;
    private final OrganisationRepository organisationRepository;
    private final InvoiceRepository invoiceRepository;
    private final GatewayPaymentWriter gatewayPaymentWriter;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAllocationRepository allocationRepository,
            CustomerRepository customerRepository,
            OrganisationRepository organisationRepository,
            InvoiceRepository invoiceRepository,
            GatewayPaymentWriter gatewayPaymentWriter) {

        this.paymentRepository = paymentRepository;
        this.allocationRepository = allocationRepository;
        this.customerRepository = customerRepository;
        this.organisationRepository = organisationRepository;
        this.invoiceRepository = invoiceRepository;
        this.gatewayPaymentWriter = gatewayPaymentWriter;
    }

    // Backward-compatible method
    @Transactional
    public Payment createPayment(
            String idempotencyKey,
            Long customerId,
            Long organisationId,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate,
            String reference) {

        return createPayment(
                idempotencyKey,
                customerId,
                organisationId,
                amount,
                currency,
                paymentDate,
                paymentDate,
                PaymentMethod.BANK_TRANSFER,
                reference
        );
    }

    // Bank transfer / cheque / gateway payment
    @Transactional
    public Payment createPayment(
            String idempotencyKey,
            Long customerId,
            Long organisationId,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate,
            LocalDate valueDate,
            PaymentMethod paymentMethod,
            String reference) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency-Key header is required");
        }

        validatePaymentDetails(
                customerId, organisationId, amount,
                currency, paymentDate);

        if (valueDate == null) {
            throw new IllegalArgumentException("Value date is required");
        }

        if (paymentMethod == null) {
            throw new IllegalArgumentException("Payment method is required");
        }

        Payment existing = paymentRepository
                .findByIdempotencyKeyAndOrganisation_Id(
                        idempotencyKey, organisationId)
                .orElse(null);

        if (existing != null) {
            return existing;
        }

        Customer customer = customerRepository
                .findByIdAndOrganisation_IdForUpdate(
                        customerId, organisationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found"));

        Organisation organisation = organisationRepository
                .findById(organisationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Organisation not found"));

        Payment payment = new Payment();
        payment.setCustomer(customer);
        payment.setOrganisation(organisation);
        payment.setAmount(amount);
        payment.setUnallocatedAmount(amount);
        payment.setCurrency(currency.toUpperCase());
        payment.setPaymentDate(paymentDate);
        payment.setValueDate(valueDate);
        payment.setPaymentMethod(paymentMethod);
        payment.setReference(reference);
        payment.setIdempotencyKey(idempotencyKey);

        Payment savedPayment = paymentRepository.save(payment);

        allocatePaymentOldestFirst(savedPayment);

        return paymentRepository.save(savedPayment);
    }

    // Gateway event processing with duplicate protection
    @Transactional
    public Payment processGatewayEvent(
            String gatewayEventId,
            Long customerId,
            Long organisationId,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate,
            String reference) {

        if (gatewayEventId == null || gatewayEventId.isBlank()) {
            throw new IllegalArgumentException(
                    "Gateway event ID is required");
        }

        if (organisationId == null) {
            throw new IllegalArgumentException(
                    "Organisation ID is required");
        }

        Payment existing = paymentRepository
                .findByGatewayEventId(gatewayEventId)
                .orElse(null);

        if (existing != null) {
            return validateGatewayPaymentOwnership(
                    existing, organisationId);
        }

        validatePaymentDetails(
                customerId, organisationId, amount,
                currency, paymentDate);

        Customer customer = customerRepository
                .findByIdAndOrganisation_IdForUpdate(
                        customerId, organisationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found"));

        Organisation organisation = organisationRepository
                .findById(organisationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Organisation not found"));

        Payment payment = new Payment();
        payment.setCustomer(customer);
        payment.setOrganisation(organisation);
        payment.setAmount(amount);
        payment.setUnallocatedAmount(amount);
        payment.setCurrency(currency.toUpperCase());
        payment.setPaymentDate(paymentDate);
        payment.setValueDate(paymentDate);
        payment.setPaymentMethod(PaymentMethod.GATEWAY);
        payment.setReference(reference);
        payment.setGatewayEventId(gatewayEventId);

        try {
            Payment savedPayment =
                    gatewayPaymentWriter.saveGatewayPayment(payment);

            allocatePaymentOldestFirst(savedPayment);

            return paymentRepository.save(savedPayment);

        } catch (DataIntegrityViolationException exception) {

            Payment duplicate = paymentRepository
                    .findByGatewayEventId(gatewayEventId)
                    .orElse(null);

            if (duplicate == null) {
                throw exception;
            }

            return validateGatewayPaymentOwnership(
                    duplicate, organisationId);
        }
    }

    // FIFO allocation with partial payment support
    private void allocatePaymentOldestFirst(Payment payment) {

        BigDecimal remaining = payment.getUnallocatedAmount();

        if (remaining == null ||
                remaining.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        List<Invoice> invoices =
                invoiceRepository.findOutstandingInvoicesOldestFirst(
                        payment.getCustomer().getId(),
                        payment.getOrganisation().getId());

        for (Invoice invoice : invoices) {

            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            if (!payment.getCurrency().equalsIgnoreCase(
                    invoice.getCurrency())) {
                continue;
            }

            BigDecimal alreadyAllocated =
                    allocationRepository.getTotalAllocatedForInvoice(
                            invoice.getId(),
                            payment.getOrganisation().getId());

            if (alreadyAllocated == null) {
                alreadyAllocated = BigDecimal.ZERO;
            }

            BigDecimal outstanding = invoice.getTotalAmount()
                    .subtract(alreadyAllocated);

            if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal allocationAmount =
                    remaining.min(outstanding);

            PaymentAllocation allocation = new PaymentAllocation();
            allocation.setPayment(payment);
            allocation.setInvoice(invoice);
            allocation.setAmount(allocationAmount);

            allocationRepository.save(allocation);

            remaining = remaining.subtract(allocationAmount);
        }

        payment.setUnallocatedAmount(remaining);
    }

    private Payment validateGatewayPaymentOwnership(
            Payment payment, Long organisationId) {

        if (!payment.getOrganisation().getId().equals(organisationId)) {
            throw new IllegalStateException(
                    "Gateway event belongs to another organisation");
        }

        return payment;
    }

    private void validatePaymentDetails(
            Long customerId,
            Long organisationId,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate) {

        if (customerId == null || organisationId == null) {
            throw new IllegalArgumentException(
                    "Customer ID and organisation ID are required");
        }

        if (amount == null ||
                amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero");
        }

        if (currency == null ||
                !currency.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException(
                    "A valid three-letter currency is required");
        }

        if (paymentDate == null) {
            throw new IllegalArgumentException(
                    "Payment date is required");
        }
    }
}
