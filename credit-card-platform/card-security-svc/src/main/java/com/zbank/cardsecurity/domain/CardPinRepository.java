package com.zbank.cardsecurity.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CardPinRepository extends JpaRepository<CardPin, UUID> {

    Optional<CardPin> findByCardNumberHash(String cardNumberHash);
}
