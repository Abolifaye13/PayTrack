package com.example.paytrack.repository.payment;

import com.example.paytrack.entity.payment.PaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentAllocationRepository
        extends JpaRepository<PaymentAllocation, Long> {

    List<PaymentAllocation> findByInvoice_Id(Long invoiceId);

    List<PaymentAllocation> findByPayment_Id(Long paymentId);

    List<PaymentAllocation> findByInvoice_IdAndPayment_Organisation_Id(
            Long invoiceId, Long organisationId);

    List<PaymentAllocation> findByPayment_IdAndPayment_Organisation_Id(
            Long paymentId, Long organisationId);

    @Query("""
        SELECT COALESCE(SUM(a.amount), 0)
        FROM PaymentAllocation a
        WHERE a.invoice.id = :invoiceId
          AND a.payment.organisation.id = :organisationId
        """)
    BigDecimal getTotalAllocatedForInvoice(
            @Param("invoiceId") Long invoiceId,
            @Param("organisationId") Long organisationId
    );
}
