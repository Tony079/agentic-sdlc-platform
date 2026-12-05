package com.zbank.customer.repository;

import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
            DocumentType documentType, String documentNumber);
}
