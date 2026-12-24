package com.example.paytrack.repository.payment;

import com.example.paytrack.entity.payment.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByOrganisation_Id(Long organisationId);

    Optional<Payment> findByIdAndOrganisation_Id(Long paymentId, Long organisationId);

    List<Payment> findByCustomer_IdAndOrganisation_Id(Long customerId, Long organisationId);

    List<Payment> findByCustomer_IdAndOrganisation_IdAndUnallocatedAmountGreaterThanOrderByValueDateAscIdAsc(
            Long customerId,
            Long organisationId,
            java.math.BigDecimal amount
    );

    Optional<Payment> findByGatewayEventId(String gatewayEventId);

    Optional<Payment> findByIdempotencyKeyAndOrganisation_Id(
            String idempotencyKey,
            Long organisationId);
}
