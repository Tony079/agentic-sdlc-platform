package com.zbank.customer.repository;

import com.zbank.customer.domain.CreditCardApplication;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditCardApplicationRepository extends JpaRepository<CreditCardApplication, Long> {

    /** Loads the application together with its customer to avoid an extra lazy query. */
    @EntityGraph(attributePaths = "customer")
    Optional<CreditCardApplication> findWithCustomerById(Long id);
}
