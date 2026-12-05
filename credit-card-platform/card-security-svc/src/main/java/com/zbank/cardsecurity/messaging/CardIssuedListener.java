package com.zbank.cardsecurity.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zbank.cardsecurity.common.messaging.EventEnvelope;
import com.zbank.cardsecurity.common.messaging.EventReader;
import com.zbank.cardsecurity.common.messaging.IdempotencyGuard;
import com.zbank.cardsecurity.messaging.events.CardIssuedEvent;
import com.zbank.cardsecurity.service.PinService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CardIssuedListener {

    private static final Logger log = LoggerFactory.getLogger(CardIssuedListener.class);
    private static final TypeReference<EventEnvelope<CardIssuedEvent>> TYPE = new TypeReference<>() {
    };

    private final EventReader reader;
    private final IdempotencyGuard idempotencyGuard;
    private final PinService pinService;

    public CardIssuedListener(EventReader reader, IdempotencyGuard idempotencyGuard, PinService pinService) {
        this.reader = reader;
        this.idempotencyGuard = idempotencyGuard;
        this.pinService = pinService;
    }

    @KafkaListener(topics = Topics.CARD_ISSUED, groupId = "${spring.application.name}")
    @Transactional
    public void onCardIssued(String message) {
        EventEnvelope<CardIssuedEvent> envelope = reader.read(message, TYPE);
        if (idempotencyGuard.firstTime(envelope)) {
            pinService.registerIssuedCard(envelope.payload());
        } else {
            log.info("Skipping duplicate event {}", envelope.eventId());
        }
    }
}
