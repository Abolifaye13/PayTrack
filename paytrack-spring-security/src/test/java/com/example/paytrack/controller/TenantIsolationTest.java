
package com.example.paytrack.controller;

import com.example.paytrack.entity.AppUser;
import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.repository.AppUserRepository;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.service.InvoiceService;
import com.example.paytrack.service.CreditNoteService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TenantIsolationTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private CreditNoteService creditNoteService;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceService invoiceService;

    @Mock
    private Authentication authentication;

    @Mock
    private AppUser userA;

    @Mock
    private Organisation organisationA;

    @Mock
    private Invoice invoiceB;

    private InvoiceController invoiceController;

    @BeforeEach
    void setUp() {
        invoiceController = new InvoiceController(
        invoiceService,
        creditNoteService,
        appUserRepository,
        invoiceRepository

        );

        when(authentication.getName())
                .thenReturn("userA@example.com");

        when(appUserRepository.findByEmail("userA@example.com"))
                .thenReturn(Optional.of(userA));

        when(userA.getOrganisation())
                .thenReturn(organisationA);

        when(organisationA.getId())
                .thenReturn(1L);
    }

    @Test
    void organisationAUserCannotAccessOrganisationBInvoice() {

        Long invoiceIdBelongingToOrganisationB = 200L;

        when(invoiceRepository.findByIdAndOrganisation_Id(
                invoiceIdBelongingToOrganisationB,
                1L
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invoiceController.getInvoiceById(
                        invoiceIdBelongingToOrganisationB,
                        authentication
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(invoiceRepository).findByIdAndOrganisation_Id(
                invoiceIdBelongingToOrganisationB,
                1L
        );
    }

    @Test
    void organisationAUserCanAccessOwnInvoice() {

        Long ownInvoiceId = 100L;

        when(invoiceRepository.findByIdAndOrganisation_Id(
                ownInvoiceId,
                1L
        )).thenReturn(Optional.of(invoiceB));

        var response = invoiceController.getInvoiceById(
                ownInvoiceId,
                authentication
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(invoiceB, response.getBody());

        verify(invoiceRepository).findByIdAndOrganisation_Id(
                ownInvoiceId,
                1L
        );
    }
}
