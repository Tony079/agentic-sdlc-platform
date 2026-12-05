package com.zbank.customer.event;

import com.zbank.customer.domain.CardType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Consumed from {@code zbank.card.application-decision}, published by the Card Service after
 * applying the allocation rules (PLATINUM / GOLD / VISA / additional documents).
 * The full card number and PIN never leave the Card Service - only a masked number is shared.
 */
public record CardDecisionEvent(
        UUID eventId,
        UUID applicationId,
        UUID customerId,
        CardDecision decision,
        CardType cardType,
        BigDecimal creditLimit,
        String maskedCardNumber,
        String reason,
        Instant occurredAt) {
}
