package com.zbank.cardsecurity.messaging.events;

import java.util.UUID;

/** Consumed from card-issuance-svc. */
public record CardIssuedEvent(
        UUID cardId,
        UUID applicationId,
        UUID customerId,
        String cardNumberHash,
        String documentNumberHash,
        String firstTimePinHash,
        String cardType,
        String maskedCardNumber) {
}
