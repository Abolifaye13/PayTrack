
package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

@Component
public class RecurringInvoiceScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(RecurringInvoiceScheduler.class);

    private static final ZoneId INDIA_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final RecurringInvoiceTemplateRepository templateRepository;
    private final RecurringInvoiceService recurringInvoiceService;

    public RecurringInvoiceScheduler(
            RecurringInvoiceTemplateRepository templateRepository,
            RecurringInvoiceService recurringInvoiceService) {

        this.templateRepository = templateRepository;
        this.recurringInvoiceService = recurringInvoiceService;
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "Asia/Kolkata")
    public void generateMonthlyInvoices() {
        generateMonthlyInvoicesForDate(LocalDate.now(INDIA_ZONE));
    }

    void generateMonthlyInvoicesForDate(LocalDate today) {

        YearMonth currentMonth = YearMonth.from(today);

        List<RecurringInvoiceTemplate> templates =
                templateRepository.findAll();

        for (RecurringInvoiceTemplate template : templates) {

            if (!Boolean.TRUE.equals(template.getActive())) {
                continue;
            }

            int configuredDay = template.getIssueDay();

            int effectiveIssueDay = Math.min(
                    configuredDay,
                    currentMonth.lengthOfMonth()
            );

            if (today.getDayOfMonth() != effectiveIssueDay) {
                continue;
            }

            try {
                recurringInvoiceService.generateInvoiceForPeriod(
                        template.getId(),
                        template.getOrganisation().getId(),
                        currentMonth.atDay(1)
                );

                logger.info(
                        "Generated recurring invoice for template {} and period {}",
                        template.getId(),
                        currentMonth.atDay(1)
                );

            } catch (IllegalStateException exception) {

                logger.info(
                        "Invoice already generated for template {} this month",
                        template.getId()
                );

            } catch (Exception exception) {

                logger.error(
                        "Failed to generate recurring invoice for template {}",
                        template.getId(),
                        exception
                );
            }
        }
    }
}
