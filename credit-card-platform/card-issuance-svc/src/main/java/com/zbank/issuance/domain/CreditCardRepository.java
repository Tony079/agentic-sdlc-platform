package com.zbank.issuance.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CreditCardRepository extends JpaRepository<CreditCard, UUID> {

    Optional<CreditCard> findByApplicationId(UUID applicationId);

    boolean existsByCardNumberHash(String cardNumberHash);
}
