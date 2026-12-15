package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.entity.payment.Payment;
import com.example.paytrack.repository.OrganisationRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.repository.payment.PaymentRepository;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class PaymentServiceTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrganisationRepository organisationRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PaymentRepository paymentRepository;
@Test
    void repeatedGatewayEventCreatesOnlyOnePayment() {

        Organisation organisation = new Organisation();
        organisation.setName("Payment-Test-" + UUID.randomUUID());

        Organisation savedOrganisation =
                organisationRepository.saveAndFlush(organisation);

        Customer customer = new Customer();
        customer.setName("Test Customer");
        customer.setEmail("test-" + UUID.randomUUID() + "@example.com");
        customer.setOrganisation(savedOrganisation);

        Customer savedCustomer =
                customerRepository.saveAndFlush(customer);

        String gatewayEventId = "evt-" + UUID.randomUUID();

        Payment firstPayment = null;

        for (int i = 0; i < 5; i++) {

            Payment payment = paymentService.processGatewayEvent(
                    gatewayEventId,
                    savedCustomer.getId(),
                    savedOrganisation.getId(),
                    new BigDecimal("1500.00"),
                    "INR",
                    LocalDate.now(),
                    "Repeated gateway event test"
            );

            if (firstPayment == null) {
                firstPayment = payment;
            } else {
                assertEquals(
                        firstPayment.getId(),
                        payment.getId(),
                        "Repeated event must return the same payment"
                );
            }
        }

        long paymentCount = paymentRepository.findAll()
                .stream()
                .filter(payment ->
                        gatewayEventId.equals(payment.getGatewayEventId()))
                .count();

        assertEquals(
                1,
                paymentCount,
                "Five repeated gateway events must create exactly one payment"
        );
    }
}