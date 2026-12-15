package com.example.paytrack.service;

import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.repository.payment.PaymentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GatewayPaymentWriter {

    private final PaymentRepository paymentRepository;

    public GatewayPaymentWriter(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Payment saveGatewayPayment(Payment payment) {
        return paymentRepository.saveAndFlush(payment);
    }
}