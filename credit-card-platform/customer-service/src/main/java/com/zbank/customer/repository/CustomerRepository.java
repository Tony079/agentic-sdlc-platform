package com.zbank.customer.repository;

import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
            DocumentType documentType, String documentNumber);
}
