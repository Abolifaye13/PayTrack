package com.example.paytrack.repository;

import com.example.paytrack.entity.invoice.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByOrganisation_Id(Long organisationId);

    List<Invoice> findByMilestone_Id(Long milestoneId);

    boolean existsByRecurringTemplateIdAndBillingPeriod(
            Long recurringTemplateId,
            LocalDate billingPeriod
    );

    Optional<Invoice> findByIdAndOrganisation_Id(
            Long invoiceId,
            Long organisationId
    );

    @Query("""
        SELECT i
        FROM Invoice i
        WHERE i.customer.id = :customerId
          AND i.organisation.id = :organisationId
          AND i.dueDate < :cutoffDate
          AND i.status = 'ISSUED'
          AND (
              i.totalAmount - COALESCE(
                  (SELECT SUM(a.amount)
                   FROM PaymentAllocation a
                   WHERE a.invoice.id = i.id),
                  0
              )
          ) > 0
        """)
    List<Invoice> findOverdueUnpaidInvoices(
            @Param("customerId") Long customerId,
            @Param("organisationId") Long organisationId,
            @Param("cutoffDate") LocalDate cutoffDate
    );

    @Query("""
        SELECT i
        FROM Invoice i
        WHERE i.customer.id = :customerId
          AND i.organisation.id = :organisationId
          AND i.status = 'ISSUED'
          AND (
              i.totalAmount - COALESCE(
                  (SELECT SUM(a.amount)
                   FROM PaymentAllocation a
                   WHERE a.invoice.id = i.id),
                  0
              )
          ) > 0
        ORDER BY i.dueDate ASC, i.id ASC
        """)
    List<Invoice> findOutstandingInvoicesOldestFirst(
            @Param("customerId") Long customerId,
            @Param("organisationId") Long organisationId
    );
}
