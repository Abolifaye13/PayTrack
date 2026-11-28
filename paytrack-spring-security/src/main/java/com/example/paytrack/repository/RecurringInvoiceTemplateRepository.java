
package com.example.paytrack.repository;

import com.example.paytrack.entity.invoice.RecurringInvoiceTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecurringInvoiceTemplateRepository
        extends JpaRepository<RecurringInvoiceTemplate, Long> {

    List<RecurringInvoiceTemplate> findByOrganisation_Id(Long organisationId);

    Optional<RecurringInvoiceTemplate> findByIdAndOrganisation_Id(
            Long id,
            Long organisationId
    );

    List<RecurringInvoiceTemplate> findByActiveTrueAndIssueDay(Integer issueDay);

    List<RecurringInvoiceTemplate> findByActiveTrueAndIssueDayGreaterThan(
            Integer issueDay
    );
}
