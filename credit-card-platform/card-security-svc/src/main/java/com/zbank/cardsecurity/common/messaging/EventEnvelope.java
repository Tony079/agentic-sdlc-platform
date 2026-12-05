package com.zbank.cardsecurity.common.messaging;

import java.time.Instant;
import java.util.UUID;

/** Common wrapper for every Kafka event exchanged between the services. */
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int version,
        Instant occurredAt,
        String correlationId,
        T payload) {

    public static <T> EventEnvelope<T> of(String eventType, String correlationId, T payload) {
        return new EventEnvelope<>(UUID.randomUUID(), eventType, 1, Instant.now(), correlationId, payload);
    }
}
