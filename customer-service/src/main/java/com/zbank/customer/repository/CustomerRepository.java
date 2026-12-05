package com.zbank.customer.repository;

import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.IdentityDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByDocumentTypeAndDocumentNumber(IdentityDocumentType documentType, String documentNumber);
}
