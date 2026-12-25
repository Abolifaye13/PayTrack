package com.example.paytrack.controller;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.customer.Customer;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.customer.CustomerRepository;
import com.example.paytrack.service.CustomerPaymentHoldService;
import com.example.paytrack.service.PaymentService;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentControllerTest {

    private final PaymentService paymentService = mock(PaymentService.class);
    private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
    private final CustomerRepository customerRepository = mock(CustomerRepository.class);
    private final CustomerPaymentHoldService holdService =
            mock(CustomerPaymentHoldService.class);

    private final PaymentController paymentController =
            new PaymentController(
                    paymentService,
                    appUserRepository,
                    customerRepository,
                    holdService);

    @Test
    void missingIdempotencyKeyReturnsBadRequest() {
        PaymentController.PaymentRequest request =
                new PaymentController.PaymentRequest();

        ResponseEntity<?> response = paymentController.createPayment(
                null, request, null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(
                Map.of("error", "Idempotency-Key header is required"),
                response.getBody());

        verifyNoInteractions(paymentService, appUserRepository);
    }

    @Test
    void blankIdempotencyKeyReturnsBadRequest() {
        PaymentController.PaymentRequest request =
                new PaymentController.PaymentRequest();

        ResponseEntity<?> response = paymentController.createPayment(
                "   ", request, null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(paymentService, appUserRepository);
    }

    @Test
    void eligibleCustomerCanUsePayNow() {
        Authentication authentication = authenticatedUser(10L);
        when(customerRepository.findByIdAndOrganisation_Id(20L, 10L))
                .thenReturn(Optional.of(mock(Customer.class)));
        when(holdService.isPaymentHoldActive(20L, 10L)).thenReturn(false);

        ResponseEntity<?> response =
                paymentController.checkPayNowEligibility(20L, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                Map.of("eligible", true, "onHold", false, "reason", ""),
                response.getBody());
    }

    @Test
    void overdueCustomerIsBlockedFromPayNow() {
        Authentication authentication = authenticatedUser(10L);
        when(customerRepository.findByIdAndOrganisation_Id(20L, 10L))
                .thenReturn(Optional.of(mock(Customer.class)));
        when(holdService.isPaymentHoldActive(20L, 10L)).thenReturn(true);

        ResponseEntity<?> response =
                paymentController.checkPayNowEligibility(20L, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(
                Map.of(
                        "eligible", false,
                        "onHold", true,
                        "reason", "Customer has an invoice more than 60 days past due."),
                response.getBody());
    }

    @Test
    void customerFromAnotherOrganisationIsNotAccessible() {
        Authentication authentication = authenticatedUser(10L);
        when(customerRepository.findByIdAndOrganisation_Id(20L, 10L))
                .thenReturn(Optional.empty());

        ResponseEntity<?> response =
                paymentController.checkPayNowEligibility(20L, authentication);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verifyNoInteractions(holdService);
    }

    private Authentication authenticatedUser(Long organisationId) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("finance@example.com");

        AppUser user = mock(AppUser.class);
        Organisation organisation = mock(Organisation.class);

        when(user.getOrganisation()).thenReturn(organisation);
        when(organisation.getId()).thenReturn(organisationId);
        when(appUserRepository.findByEmail("finance@example.com"))
                .thenReturn(Optional.of(user));

        return authentication;
    }
}
