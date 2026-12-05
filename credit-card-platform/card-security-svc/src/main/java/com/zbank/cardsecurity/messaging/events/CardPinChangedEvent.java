package com.zbank.cardsecurity.messaging.events;

import java.time.Instant;
import java.util.UUID;

/** Published when the first-time PIN has been replaced. card-issuance-svc marks the card ACTIVE. */
public record CardPinChangedEvent(UUID cardId, UUID customerId, String auditEvent, Instant changedAt) {

    public static final String TYPE = "CardPinChanged";
}
