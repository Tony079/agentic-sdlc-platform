package com.zbank.issuance.messaging.events;

import java.util.UUID;

/** Published for card-security-svc. Carries hashes only - never the card number or PIN in clear. */
public record CardIssuedEvent(
        UUID cardId,
        UUID applicationId,
        UUID customerId,
        String cardNumberHash,
        String documentNumberHash,
        String firstTimePinHash,
        String cardType,
        String maskedCardNumber) {

    public static final String TYPE = "CardIssued";
}
