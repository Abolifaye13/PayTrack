package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final CustomerRepository customerRepository;
    private final OrganisationRepository organisationRepository;
    private final GatewayPaymentWriter gatewayPaymentWriter;

    public PaymentService(
            PaymentRepository paymentRepository,
            CustomerRepository customerRepository,
            OrganisationRepository organisationRepository,
            GatewayPaymentWriter gatewayPaymentWriter) {

        this.paymentRepository = paymentRepository;
        this.customerRepository = customerRepository;
        this.organisationRepository = organisationRepository;
        this.gatewayPaymentWriter = gatewayPaymentWriter;
    }

    @Transactional
    public Payment createPayment(
            String idempotencyKey,
            Long customerId,
            Long organisationId,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate,
            String reference) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency-Key header is required");
        }

        validatePaymentDetails(
                customerId, organisationId, amount, currency, paymentDate);

        Payment existingPayment = paymentRepository
                .findByIdempotencyKeyAndOrganisation_Id(
                        idempotencyKey, organisationId)
                .orElse(null);

        if (existingPayment != null) {
            return existingPayment;
        }

        Organisation organisation = organisationRepository
                .findById(organisationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Organisation not found"));

        Customer customer = customerRepository
                .findByIdAndOrganisation_Id(customerId, organisationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found"));

        Payment payment = new Payment();
        payment.setCustomer(customer);
        payment.setOrganisation(organisation);
        payment.setAmount(amount);
        payment.setCurrency(currency.toUpperCase());
        payment.setPaymentDate(paymentDate);
        payment.setReference(reference);
        payment.setIdempotencyKey(idempotencyKey);

        return paymentRepository.save(payment);
    }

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

        Payment existingPayment = paymentRepository
                .findByGatewayEventId(gatewayEventId)
                .orElse(null);

        if (existingPayment != null) {
            return validateGatewayPaymentOwnership(
                    existingPayment, organisationId);
        }

        validatePaymentDetails(
                customerId, organisationId, amount, currency, paymentDate);

        Organisation organisation = organisationRepository
                .findById(organisationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Organisation not found"));

        Customer customer = customerRepository
                .findByIdAndOrganisation_Id(customerId, organisationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found"));

        Payment payment = new Payment();
        payment.setCustomer(customer);
        payment.setOrganisation(organisation);
        payment.setAmount(amount);
        payment.setCurrency(currency.toUpperCase());
        payment.setPaymentDate(paymentDate);
        payment.setReference(reference);
        payment.setGatewayEventId(gatewayEventId);

        try {
            return gatewayPaymentWriter.saveGatewayPayment(payment);
        } catch (DataIntegrityViolationException exception) {
            Payment duplicatePayment = paymentRepository
                    .findByGatewayEventId(gatewayEventId)
                    .orElse(null);

            if (duplicatePayment == null) {
                throw exception;
            }

            return validateGatewayPaymentOwnership(
                    duplicatePayment, organisationId);
        }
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

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero");
        }

        if (currency == null || !currency.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException(
                    "A valid three-letter currency is required");
        }

        if (paymentDate == null) {
            throw new IllegalArgumentException(
                    "Payment date is required");
        }
    }
}