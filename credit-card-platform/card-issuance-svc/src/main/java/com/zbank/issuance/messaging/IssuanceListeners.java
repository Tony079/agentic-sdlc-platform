package com.zbank.issuance.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zbank.issuance.common.messaging.EventEnvelope;
import com.zbank.issuance.common.messaging.EventReader;
import com.zbank.issuance.common.messaging.IdempotencyGuard;
import com.zbank.issuance.messaging.events.ApplicationScoredEvent;
import com.zbank.issuance.messaging.events.CardPinChangedEvent;
import com.zbank.issuance.service.IssuanceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class IssuanceListeners {

    private static final Logger log = LoggerFactory.getLogger(IssuanceListeners.class);
    private static final TypeReference<EventEnvelope<ApplicationScoredEvent>> SCORED = new TypeReference<>() {
    };
    private static final TypeReference<EventEnvelope<CardPinChangedEvent>> PIN_CHANGED = new TypeReference<>() {
    };

    private final EventReader reader;
    private final IdempotencyGuard idempotencyGuard;
    private final IssuanceService service;

    public IssuanceListeners(EventReader reader, IdempotencyGuard idempotencyGuard, IssuanceService service) {
        this.reader = reader;
        this.idempotencyGuard = idempotencyGuard;
        this.service = service;
    }

    @KafkaListener(topics = Topics.APPLICATION_SCORED, groupId = "${spring.application.name}")
    @Transactional
    public void onApplicationScored(String message) {
        EventEnvelope<ApplicationScoredEvent> envelope = reader.read(message, SCORED);
        if (idempotencyGuard.firstTime(envelope)) {
            service.handleScoredApplication(envelope.payload());
        } else {
            log.info("Skipping duplicate event {}", envelope.eventId());
        }
    }

    @KafkaListener(topics = Topics.CARD_PIN_CHANGED, groupId = "${spring.application.name}")
    @Transactional
    public void onPinChanged(String message) {
        EventEnvelope<CardPinChangedEvent> envelope = reader.read(message, PIN_CHANGED);
        if (idempotencyGuard.firstTime(envelope)) {
            service.handlePinChanged(envelope.payload());
        } else {
            log.info("Skipping duplicate event {}", envelope.eventId());
        }
    }
}
