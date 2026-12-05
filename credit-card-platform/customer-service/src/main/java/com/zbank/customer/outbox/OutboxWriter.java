package com.zbank.customer.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Stores an event in the outbox table. {@code Propagation.MANDATORY} makes it fail fast if it is
 * ever called outside the business transaction - the whole point is that the event is saved
 * atomically with the data it describes.
 */
@Component
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxWriter(OutboxEventRepository repository, ObjectMapper objectMapper, Clock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent write(String topic, String key, UUID eventId, Object event) {
        return repository.save(OutboxEvent.pending(eventId, event.getClass().getSimpleName(), topic, key,
                toJson(event), Instant.now(clock)));
    }

    private String toJson(Object event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            // Rolls back the business transaction: never store data without its event.
            throw new IllegalStateException("Could not serialise " + event.getClass().getSimpleName(), e);
        }
    }
}
