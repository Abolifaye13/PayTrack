package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.Invoice;
import com.example.paytrack.entity.invoice.InvoiceLine;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplateLine;
import com.example.paytrack.repository.InvoiceRepository;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class RecurringInvoiceServiceTest {

    @Mock
    private RecurringInvoiceTemplateRepository templateRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceService invoiceService;

    @Mock
    private RecurringInvoiceTemplate template;

    private RecurringInvoiceService service;

    private final LocalDate period = LocalDate.of(2026, 12, 1);

    @BeforeEach
    void setUp() {
        service = new RecurringInvoiceService(
                templateRepository,
                invoiceRepository,
                invoiceService
        );
    }

    @Test
    void rejectsMissingTemplateId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoiceForPeriod(null, 1L, period));
    }

    @Test
    void rejectsMissingOrganisationId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoiceForPeriod(7L, null, period));
    }

    @Test
    void rejectsMissingBillingPeriod() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, null));
    }

    @Test
    void rejectsInvalidBillingPeriod() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoiceForPeriod(
                        7L, 1L, period.plusDays(1)));
    }

    @Test
    void rejectsMissingTemplate() {
        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, period));
    }

    @Test
    void rejectsInactiveTemplate() {
        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.of(template));

        when(template.getActive()).thenReturn(false);

        assertThrows(IllegalStateException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, period));
    }

    @Test
    void rejectsTemplateWithoutLines() {
        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.of(template));

        when(template.getActive()).thenReturn(true);
        when(template.getLines()).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, period));
    }

    @Test
    void rejectsNullTemplateLines() {
        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.of(template));

        when(template.getActive()).thenReturn(true);
        when(template.getLines()).thenReturn(null);

        assertThrows(IllegalStateException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, period));
    }

    @Test
    void rejectsDuplicateBillingPeriod() {
        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.of(template));

        when(template.getActive()).thenReturn(true);

        when(template.getLines()).thenReturn(
                List.of(mock(RecurringInvoiceTemplateLine.class)));

        when(invoiceRepository
                .existsByRecurringTemplateIdAndBillingPeriod(7L, period))
                .thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.generateInvoiceForPeriod(7L, 1L, period));

        verifyNoInteractions(invoiceService);
    }

    @Test
    void createsAndIssuesRecurringInvoice() {

        Organisation organisation = mock(Organisation.class);

        RecurringInvoiceTemplateLine templateLine =
                mock(RecurringInvoiceTemplateLine.class);

        when(templateRepository.findByIdAndOrganisation_Id(7L, 1L))
                .thenReturn(Optional.of(template));

        when(template.getActive()).thenReturn(true);
        when(template.getLines()).thenReturn(List.of(templateLine));
        when(template.getOrganisation()).thenReturn(organisation);
        when(template.getCurrency()).thenReturn("INR");
        when(template.getSupplierState()).thenReturn("Maharashtra");
        when(template.getCustomerState()).thenReturn("Maharashtra");
        when(template.getRetentionPercentage()).thenReturn(BigDecimal.ZERO);

        when(templateLine.getQuantity()).thenReturn(BigDecimal.ONE);
        when(templateLine.getUnitPrice()).thenReturn(new BigDecimal("1000"));
        when(templateLine.getDiscount()).thenReturn(BigDecimal.ZERO);
        when(templateLine.getGstRate()).thenReturn(new BigDecimal("18"));
        when(templateLine.getCurrency()).thenReturn("INR");

        when(invoiceRepository
                .existsByRecurringTemplateIdAndBillingPeriod(7L, period))
                .thenReturn(false);

        Invoice draft = mock(Invoice.class);
        when(draft.getId()).thenReturn(99L);

        Invoice issued = new Invoice();
        issued.setStatus("ISSUED");

        when(invoiceService.createDraft(any(Invoice.class), anyList()))
                .thenAnswer(invocation -> {
                    Invoice invoice = invocation.getArgument(0);
                    List<InvoiceLine> lines = invocation.getArgument(1);

                    assertEquals(organisation, invoice.getOrganisation());
                    assertEquals("INR", invoice.getCurrency());
                    assertEquals(7L, invoice.getRecurringTemplateId());
                    assertEquals(period, invoice.getBillingPeriod());

                    assertEquals(1, lines.size());
                    assertEquals(new BigDecimal("1000"),
                            lines.get(0).getUnitPrice());
                    assertEquals(new BigDecimal("18"),
                            lines.get(0).getGstRate());

                    return draft;
                });

        when(invoiceService.issueInvoice(99L)).thenReturn(issued);

        Invoice result = service.generateInvoiceForPeriod(7L, 1L, period);

        assertSame(issued, result);
        assertEquals("ISSUED", result.getStatus());

        verify(invoiceService).createDraft(any(Invoice.class), anyList());
        verify(invoiceService).issueInvoice(99L);
    }
}
