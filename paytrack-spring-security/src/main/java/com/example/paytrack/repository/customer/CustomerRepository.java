package com.example.paytrack.repository.customer;

import com.example.paytrack.entity.customer.Customer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByOrganisation_Id(Long organisationId);

    Optional<Customer> findByIdAndOrganisation_Id(
            Long customerId, Long organisationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c FROM Customer c
        WHERE c.id = :customerId
          AND c.organisation.id = :organisationId
        """)
    Optional<Customer> findByIdAndOrganisation_IdForUpdate(
            @Param("customerId") Long customerId,
            @Param("organisationId") Long organisationId
    );
}
