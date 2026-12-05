package com.zbank.customer.repository;

import com.zbank.customer.domain.CreditCardApplication;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CreditCardApplicationRepository extends JpaRepository<CreditCardApplication, UUID> {

    /** Loads the application together with its customer to avoid an extra lazy query. */
    @EntityGraph(attributePaths = "customer")
    Optional<CreditCardApplication> findWithCustomerById(UUID id);
}
