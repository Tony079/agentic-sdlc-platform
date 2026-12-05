package com.zbank.issuance.api.dto;

import com.zbank.issuance.domain.CardStatus;
import com.zbank.issuance.domain.CreditCard;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Card details without the card number or PIN. */
public record CardResponse(
        UUID cardId,
        UUID applicationId,
        UUID customerId,
        String maskedCardNumber,
        String cardType,
        BigDecimal creditLimit,
        LocalDate expiryDate,
        CardStatus status,
        Instant issuedAt,
        Instant activatedAt) {

    public static CardResponse from(CreditCard card) {
        return new CardResponse(card.getCardId(), card.getApplicationId(), card.getCustomerId(),
                card.getMaskedNumber(), card.getCardType(), card.getCreditLimit(), card.getExpiryDate(),
                card.getStatus(), card.getIssuedAt(), card.getActivatedAt());
    }
}
