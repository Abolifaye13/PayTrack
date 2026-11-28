
package com.example.paytrack.service;

import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import com.example.paytrack.repository.RecurringInvoiceTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class RecurringInvoiceScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(RecurringInvoiceScheduler.class);

    private final RecurringInvoiceTemplateRepository templateRepository;
    private final RecurringInvoiceService recurringInvoiceService;

    public RecurringInvoiceScheduler(
            RecurringInvoiceTemplateRepository templateRepository,
            RecurringInvoiceService recurringInvoiceService
    ) {
        this.templateRepository = templateRepository;
        this.recurringInvoiceService = recurringInvoiceService;
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "Asia/Kolkata")
    public void generateDueRecurringInvoices() {

        LocalDate today = LocalDate.now();
        LocalDate billingPeriod = today.withDayOfMonth(1);

        List<RecurringInvoiceTemplate> dueTemplates =
                templateRepository.findByActiveTrueAndIssueDay(
                        today.getDayOfMonth()
                );

        if (today.getDayOfMonth() == today.lengthOfMonth()) {
            List<RecurringInvoiceTemplate> monthEndTemplates =
                    templateRepository.findByActiveTrueAndIssueDayGreaterThan(
                            today.getDayOfMonth()
                    );

            for (RecurringInvoiceTemplate template : monthEndTemplates) {
                if (template.getIssueDay() > today.lengthOfMonth()) {
                    dueTemplates.add(template);
                }
            }
        }

        for (RecurringInvoiceTemplate template : dueTemplates) {
            try {
                recurringInvoiceService.generateInvoiceForPeriod(
                        template.getId(),
                        template.getOrganisation().getId(),
                        billingPeriod
                );

                logger.info(
                        "Generated recurring invoice for template {} and period {}",
                        template.getId(),
                        billingPeriod
                );

            } catch (Exception exception) {
                logger.error(
                        "Could not generate recurring invoice for template {}: {}",
                        template.getId(),
                        exception.getMessage()
                );
            }
        }
    }
}
