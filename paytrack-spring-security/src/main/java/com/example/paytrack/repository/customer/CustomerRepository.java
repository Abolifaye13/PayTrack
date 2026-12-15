package com.example.paytrack.repository.customer;

import com.example.paytrack.entity.customer.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByOrganisation_Id(Long organisationId);

    Optional<Customer> findByIdAndOrganisation_Id(Long customerId, Long organisationId);
}
