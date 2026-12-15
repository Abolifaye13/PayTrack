package com.example.paytrack.controller;

import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.service.PaymentService;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentControllerTest {

    private final PaymentService paymentService =
            mock(PaymentService.class);

    private final AppUserRepository appUserRepository =
            mock(AppUserRepository.class);

    private final PaymentController paymentController =
            new PaymentController(paymentService, appUserRepository);

    @Test
    void missingIdempotencyKeyReturnsBadRequest() {

        PaymentController.PaymentRequest request =
                new PaymentController.PaymentRequest();

        ResponseEntity<?> response = paymentController.createPayment(
                null,
                request,
                null
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        assertEquals(
                Map.of("error", "Idempotency-Key header is required"),
                response.getBody()
        );

        verifyNoInteractions(paymentService, appUserRepository);
    }

    @Test
    void blankIdempotencyKeyReturnsBadRequest() {

        PaymentController.PaymentRequest request =
                new PaymentController.PaymentRequest();

        ResponseEntity<?> response = paymentController.createPayment(
                "   ",
                request,
                null
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        verifyNoInteractions(paymentService, appUserRepository);
    }
}