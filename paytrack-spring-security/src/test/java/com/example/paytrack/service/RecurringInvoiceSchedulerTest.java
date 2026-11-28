
package com.example.paytrack.service;

import com.example.paytrack.entity.Organisation;
import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecurringInvoiceSchedulerTest {

    @Mock
    private RecurringInvoiceTemplateRepository templateRepository;

    @Mock
    private RecurringInvoiceService recurringInvoiceService;

    @Mock
    private RecurringInvoiceTemplate template;

    @Mock
    private Organisation organisation;

    private RecurringInvoiceScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new RecurringInvoiceScheduler(
                templateRepository,
                recurringInvoiceService
        );

        when(templateRepository.findAll())
                .thenReturn(List.of(template));

        lenient().when(template.getActive()).thenReturn(true);
        lenient().when(template.getIssueDay()).thenReturn(15);
        lenient().when(template.getId()).thenReturn(7L);
        lenient().when(template.getOrganisation()).thenReturn(organisation);
        lenient().when(organisation.getId()).thenReturn(2L);
    }

    @Test
    void generatesInvoiceWhenTodayIsIssueDay() {
        LocalDate today = LocalDate.of(2026, 11, 15);

        scheduler.generateMonthlyInvoicesForDate(today);

        verify(recurringInvoiceService).generateInvoiceForPeriod(
                7L,
                2L,
                LocalDate.of(2026, 11, 1)
        );
    }

    @Test
    void doesNotGenerateInvoiceBeforeIssueDay() {
        LocalDate today = LocalDate.of(2026, 11, 14);

        scheduler.generateMonthlyInvoicesForDate(today);

        verify(recurringInvoiceService, never())
                .generateInvoiceForPeriod(
                        anyLong(),
                        anyLong(),
                        any(LocalDate.class)
                );
    }

    @Test
    void generatesInvoiceOnLastDayOfShortMonth() {
        when(template.getIssueDay()).thenReturn(31);

        LocalDate today = LocalDate.of(2026, 2, 28);

        scheduler.generateMonthlyInvoicesForDate(today);

        verify(recurringInvoiceService).generateInvoiceForPeriod(
                7L,
                2L,
                LocalDate.of(2026, 2, 1)
        );
    }

    @Test
    void skipsInactiveTemplate() {
        when(template.getActive()).thenReturn(false);

        LocalDate today = LocalDate.of(2026, 11, 15);

        scheduler.generateMonthlyInvoicesForDate(today);

        verify(recurringInvoiceService, never())
                .generateInvoiceForPeriod(
                        anyLong(),
                        anyLong(),
                        any(LocalDate.class)
                );
    }
}
