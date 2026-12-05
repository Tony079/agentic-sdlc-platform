package com.zbank.application.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zbank.application.common.messaging.EventEnvelope;
import com.zbank.application.common.messaging.EventReader;
import com.zbank.application.common.messaging.IdempotencyGuard;
import com.zbank.application.messaging.events.ApplicationDecidedEvent;
import com.zbank.application.service.CardApplicationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ApplicationDecidedListener {

    private static final Logger log = LoggerFactory.getLogger(ApplicationDecidedListener.class);
    private static final TypeReference<EventEnvelope<ApplicationDecidedEvent>> TYPE = new TypeReference<>() {
    };

    private final EventReader reader;
    private final IdempotencyGuard idempotencyGuard;
    private final CardApplicationService service;

    public ApplicationDecidedListener(EventReader reader, IdempotencyGuard idempotencyGuard,
                                      CardApplicationService service) {
        this.reader = reader;
        this.idempotencyGuard = idempotencyGuard;
        this.service = service;
    }

    @KafkaListener(topics = Topics.APPLICATION_DECIDED, groupId = "${spring.application.name}")
    @Transactional
    public void onDecision(String message) {
        EventEnvelope<ApplicationDecidedEvent> envelope = reader.read(message, TYPE);
        if (!idempotencyGuard.firstTime(envelope)) {
            log.info("Skipping duplicate event {}", envelope.eventId());
            return;
        }
        service.applyDecision(envelope.payload());
    }
}
