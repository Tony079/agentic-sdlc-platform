package com.zbank.cardsecurity.common.messaging;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records an event as processed. Returns false if it was already handled. */
@Component
public class IdempotencyGuard {

    private final ProcessedEventRepository repository;

    public IdempotencyGuard(ProcessedEventRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(EventEnvelope<?> envelope) {
        if (repository.existsById(envelope.eventId())) {
            return false;
        }
        repository.save(new ProcessedEvent(envelope.eventId(), envelope.eventType()));
        return true;
    }
}
