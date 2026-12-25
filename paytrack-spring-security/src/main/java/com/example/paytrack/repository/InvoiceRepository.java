package com.example.paytrack.repository;

import com.example.paytrack.entity.invoice.Invoice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);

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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM Invoice i
            WHERE i.id = :id
            AND i.organisation.id = :organisationId
            """)
    Optional<Invoice> findTenantInvoiceForUpdate(
            @Param("id") Long id,
            @Param("organisationId") Long organisationId
    );

    @Query("""
            SELECT i
            FROM Invoice i
            WHERE i.customer.id = :customerId
              AND i.organisation.id = :organisationId
              AND i.dueDate < :cutoffDate
              AND i.status = 'ISSUED'
              AND (
                  i.totalAmount
                  - COALESCE(
                      (SELECT SUM(a.amount)
                       FROM PaymentAllocation a
                       WHERE a.invoice.id = i.id
                         AND a.payment.organisation.id = :organisationId),
                      0
                  )
                  - COALESCE(
                      (SELECT SUM(cn.amount)
                       FROM CreditNote cn
                       WHERE cn.invoice.id = i.id
                         AND cn.organisation.id = :organisationId
                         AND cn.status = 'ISSUED'),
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
