package com.zbank.cardsecurity.common.messaging;

import com.zbank.cardsecurity.common.web.CorrelationIdFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Queues an event in the outbox. Must run inside the caller's transaction so data and event commit together. */
@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public <T> EventEnvelope<T> enqueue(String topic, String key, String eventType, T payload) {
        EventEnvelope<T> envelope = EventEnvelope.of(eventType, CorrelationIdFilter.current(), payload);
        try {
            repository.save(new OutboxEvent(envelope.eventId(), key, topic, eventType,
                    objectMapper.writeValueAsString(envelope)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise event " + eventType, e);
        }
        return envelope;
    }
}
