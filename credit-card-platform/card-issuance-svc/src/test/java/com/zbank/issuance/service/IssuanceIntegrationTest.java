package com.zbank.issuance.service;

import com.zbank.issuance.common.messaging.OutboxEvent;
import com.zbank.issuance.common.messaging.OutboxEventRepository;
import com.zbank.issuance.common.messaging.ProcessedEventRepository;
import com.zbank.issuance.domain.ApplicationDecisionRepository;
import com.zbank.issuance.domain.CardStatus;
import com.zbank.issuance.domain.CreditCard;
import com.zbank.issuance.domain.CreditCardRepository;
import com.zbank.issuance.domain.Decision;
import com.zbank.issuance.messaging.IssuanceListeners;
import com.zbank.issuance.messaging.Topics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class IssuanceIntegrationTest {

    private static final String DOC_HASH = "d".repeat(64);

    @Autowired
    IssuanceListeners listeners;
    @Autowired
    CreditCardRepository cardRepository;
    @Autowired
    ApplicationDecisionRepository decisionRepository;
    @Autowired
    OutboxEventRepository outboxRepository;
    @Autowired
    ProcessedEventRepository processedEventRepository;

    @BeforeEach
    void clean() {
        outboxRepository.deleteAll();
        processedEventRepository.deleteAll();
        cardRepository.deleteAll();
        decisionRepository.deleteAll();
    }

    @Test
    void approvedApplicationGetsCardAndTwoEvents() {
        UUID applicationId = UUID.randomUUID();

        listeners.onApplicationScored(scored(UUID.randomUUID(), applicationId, 300));

        CreditCard card = cardRepository.findByApplicationId(applicationId).orElseThrow();
        assertThat(card.getCardType()).isEqualTo("GOLD");
        assertThat(card.getCreditLimit()).isEqualByComparingTo("20000");
        assertThat(card.getStatus()).isEqualTo(CardStatus.ISSUED);
        assertThat(card.getMaskedNumber()).matches("XXXX-XXXX-XXXX-\\d{4}");

        List<OutboxEvent> events = outboxRepository.findAll();
        assertThat(events).extracting(OutboxEvent::getTopic)
                .containsExactlyInAnyOrder(Topics.CARD_ISSUED, Topics.APPLICATION_DECIDED);
        OutboxEvent issued = events.stream().filter(e -> e.getTopic().equals(Topics.CARD_ISSUED)).findFirst()
                .orElseThrow();
        assertThat(issued.getPayload())
                .contains(card.getCardNumberHash())
                .contains(DOC_HASH)
                .containsPattern("\"firstTimePinHash\":\"\\$2a\\$10\\$")
                .doesNotContainPattern("\\d{16}");
        OutboxEvent decided = events.stream().filter(e -> e.getTopic().equals(Topics.APPLICATION_DECIDED))
                .findFirst().orElseThrow();
        assertThat(decided.getPayload()).contains("\"decision\":\"APPROVED\"").contains(card.getMaskedNumber());
    }

    @Test
    void lowScoreRequestsDocumentsWithoutCard() {
        UUID applicationId = UUID.randomUUID();

        listeners.onApplicationScored(scored(UUID.randomUUID(), applicationId, 50));

        assertThat(cardRepository.findByApplicationId(applicationId)).isEmpty();
        assertThat(decisionRepository.findById(applicationId)).get()
                .extracting(d -> d.getDecision()).isEqualTo(Decision.ADDITIONAL_DOCS_REQUIRED);
        assertThat(outboxRepository.findAll()).singleElement()
                .satisfies(e -> assertThat(e.getPayload()).contains("ADDITIONAL_DOCS_REQUIRED"));
    }

    @Test
    void sameApplicationIsOnlyDecidedOnce() {
        UUID applicationId = UUID.randomUUID();

        listeners.onApplicationScored(scored(UUID.randomUUID(), applicationId, 500));
        listeners.onApplicationScored(scored(UUID.randomUUID(), applicationId, 500)); // new event id, same app

        assertThat(cardRepository.count()).isEqualTo(1);
        assertThat(outboxRepository.count()).isEqualTo(2);
    }

    @Test
    void pinChangeActivatesCard() {
        UUID applicationId = UUID.randomUUID();
        listeners.onApplicationScored(scored(UUID.randomUUID(), applicationId, 150));
        CreditCard card = cardRepository.findByApplicationId(applicationId).orElseThrow();

        listeners.onPinChanged("""
                {"eventId":"%s","eventType":"CardPinChanged","version":1,"occurredAt":"2026-12-05T10:00:00Z",
                 "correlationId":"c","payload":{"cardId":"%s","customerId":"%s","auditEvent":"PIN_GENERATED",
                 "changedAt":"2026-12-05T10:00:00Z"}}
                """.formatted(UUID.randomUUID(), card.getCardId(), card.getCustomerId()));

        CreditCard activated = cardRepository.findById(card.getCardId()).orElseThrow();
        assertThat(activated.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(activated.getActivatedAt()).isNotNull();
    }

    private static String scored(UUID eventId, UUID applicationId, int score) {
        return """
                {"eventId":"%s","eventType":"ApplicationScored","version":1,"occurredAt":"2026-12-05T10:00:00Z",
                 "correlationId":"corr-1","payload":{"applicationId":"%s","customerId":"%s",
                 "documentNumberHash":"%s","creditScore":%d,"scoreSource":"CALCULATED"}}
                """.formatted(eventId, applicationId, UUID.randomUUID(), DOC_HASH, score);
    }
}
