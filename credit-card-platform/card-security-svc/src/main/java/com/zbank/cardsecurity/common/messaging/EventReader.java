package com.zbank.cardsecurity.common.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Optional;

import static com.zbank.cardsecurity.common.web.CorrelationIdFilter.MDC_KEY;

/** Parses a raw Kafka message into a typed envelope and restores the correlation id in the MDC. */
@Component
public class EventReader {

    private final ObjectMapper objectMapper;

    public EventReader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> EventEnvelope<T> read(String json, TypeReference<EventEnvelope<T>> type) {
        try {
            EventEnvelope<T> envelope = objectMapper.readValue(json, type);
            if (envelope.eventId() == null || envelope.payload() == null) {
                throw new NonRetryableEventException("Event is missing eventId or payload");
            }
            Optional.ofNullable(envelope.correlationId()).ifPresent(id -> MDC.put(MDC_KEY, id));
            return envelope;
        } catch (NonRetryableEventException e) {
            throw e;
        } catch (Exception e) {
            throw new NonRetryableEventException("Malformed event: " + e.getMessage());
        }
    }

    /** Errors that retrying cannot fix: the record goes straight to the dead-letter topic. */
    public static class NonRetryableEventException extends RuntimeException {
        public NonRetryableEventException(String message) {
            super(message);
        }
    }
}
