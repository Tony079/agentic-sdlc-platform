package com.zbank.issuance.messaging.events;

import java.time.Instant;
import java.util.UUID;

/** Consumed from card-security-svc: the first-time PIN was replaced, so the card becomes ACTIVE. */
public record CardPinChangedEvent(UUID cardId, UUID customerId, String auditEvent, Instant changedAt) {
}
