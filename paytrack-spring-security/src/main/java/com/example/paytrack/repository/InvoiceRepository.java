
package com.example.paytrack.repository;

import com.example.paytrack.entity.invoice.Invoice;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
                        LocalDate billingPeriod);

        Optional<Invoice> findByIdAndOrganisation_Id(
                        Long invoiceId,
                        Long organisationId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("""
                        SELECT i FROM Invoice i
                        WHERE i.id = :id
                        AND i.organisation.id = :organisationId
                        """)
        Optional<Invoice> findTenantInvoiceForUpdate(
                        @Param("id") Long id,
                        @Param("organisationId") Long organisationId);
}
