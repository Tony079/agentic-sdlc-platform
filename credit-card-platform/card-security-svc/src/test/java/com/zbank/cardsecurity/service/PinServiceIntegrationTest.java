package com.zbank.cardsecurity.service;

import com.zbank.cardsecurity.api.dto.PinChangeRequest;
import com.zbank.cardsecurity.api.dto.PinChangeResponse;
import com.zbank.cardsecurity.common.messaging.OutboxEventRepository;
import com.zbank.cardsecurity.common.messaging.ProcessedEventRepository;
import com.zbank.cardsecurity.common.security.HashingService;
import com.zbank.cardsecurity.common.web.BusinessException;
import com.zbank.cardsecurity.domain.AuditEventType;
import com.zbank.cardsecurity.domain.CardPin;
import com.zbank.cardsecurity.domain.CardPinRepository;
import com.zbank.cardsecurity.domain.PinAuditRepository;
import com.zbank.cardsecurity.messaging.CardIssuedListener;
import com.zbank.cardsecurity.messaging.Topics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class PinServiceIntegrationTest {

    private static final String CARD_NUMBER = "4111111111111111";
    private static final String FIRST_PIN = "4826";
    private static final String DOCUMENT = "P1234567";

    @Autowired
    PinService pinService;
    @Autowired
    CardIssuedListener listener;
    @Autowired
    CardPinRepository pinRepository;
    @Autowired
    PinAuditRepository auditRepository;
    @Autowired
    OutboxEventRepository outboxRepository;
    @Autowired
    ProcessedEventRepository processedEventRepository;
    @Autowired
    HashingService hashing;
    @Autowired
    PasswordEncoder encoder;

    private UUID cardId;

    @BeforeEach
    void issueCard() {
        outboxRepository.deleteAll();
        processedEventRepository.deleteAll();
        auditRepository.deleteAll();
        pinRepository.deleteAll();
        cardId = UUID.randomUUID();
        listener.onCardIssued(issuedEvent(UUID.randomUUID()));
    }

    @Test
    void changesPinAndRecordsPinGeneratedAudit() {
        PinChangeResponse response = pinService.changeFirstTimePin(request(FIRST_PIN, "p1234567", "7391"), "10.0.0.1");

        assertThat(response.status()).isEqualTo("PIN_GENERATED");
        assertThat(response.maskedCardNumber()).isEqualTo("XXXX-XXXX-XXXX-1111");
        CardPin pin = pinRepository.findById(cardId).orElseThrow();
        assertThat(pin.isFirstTimeUsed()).isTrue();
        assertThat(encoder.matches("7391", pin.getPinHash())).isTrue();
        assertThat(auditRepository.findByCardIdOrderByAuditIdAsc(cardId))
                .extracting(a -> a.getEventType())
                .containsExactly(AuditEventType.FIRST_PIN_ISSUED, AuditEventType.PIN_GENERATED);
        assertThat(outboxRepository.findAll()).singleElement()
                .satisfies(e -> assertThat(e.getTopic()).isEqualTo(Topics.CARD_PIN_CHANGED));
    }

    @Test
    void wrongFirstTimePinCountsAttemptAndIsAudited() {
        assertError(() -> pinService.changeFirstTimePin(request("1357", DOCUMENT, "7391"), "ip"),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");

        assertThat(pinRepository.findById(cardId).orElseThrow().getFailedAttempts()).isEqualTo(1);
        assertThat(auditRepository.findByCardIdOrderByAuditIdAsc(cardId)).extracting(a -> a.getEventType())
                .contains(AuditEventType.PIN_CHANGE_FAILED);
        assertThat(outboxRepository.count()).isZero();
    }

    @Test
    void wrongDocumentIsRejected() {
        assertError(() -> pinService.changeFirstTimePin(request(FIRST_PIN, "X9999999", "7391"), "ip"),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
    }

    @Test
    void unknownCardLooksLikeBadCredentials() {
        PinChangeRequest unknown = new PinChangeRequest("5555555555554444", FIRST_PIN, DOCUMENT, "7391", "7391");
        assertError(() -> pinService.changeFirstTimePin(unknown, "ip"), HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
    }

    @Test
    void locksAfterThreeFailuresEvenForCorrectPinAfterwards() {
        assertError(() -> pinService.changeFirstTimePin(request("1357", DOCUMENT, "7391"), "ip"),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        assertError(() -> pinService.changeFirstTimePin(request("1357", DOCUMENT, "7391"), "ip"),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        assertError(() -> pinService.changeFirstTimePin(request("1357", DOCUMENT, "7391"), "ip"),
                HttpStatus.LOCKED, "CARD_LOCKED");

        assertError(() -> pinService.changeFirstTimePin(request(FIRST_PIN, DOCUMENT, "7391"), "ip"),
                HttpStatus.LOCKED, "CARD_LOCKED");
        assertThat(auditRepository.findByCardIdOrderByAuditIdAsc(cardId)).extracting(a -> a.getEventType())
                .contains(AuditEventType.CARD_LOCKED, AuditEventType.PIN_CHANGE_BLOCKED);
    }

    @Test
    void secondChangeIsRejected() {
        pinService.changeFirstTimePin(request(FIRST_PIN, DOCUMENT, "7391"), "ip");

        assertError(() -> pinService.changeFirstTimePin(request(FIRST_PIN, DOCUMENT, "2580"), "ip"),
                HttpStatus.CONFLICT, "PIN_ALREADY_CHANGED");
    }

    @Test
    void weakOrReusedPinIsRejectedWithoutConsumingFirstTimePin() {
        assertError(() -> pinService.changeFirstTimePin(request(FIRST_PIN, DOCUMENT, "1111"), "ip"),
                HttpStatus.UNPROCESSABLE_ENTITY, "WEAK_PIN");
        assertError(() -> pinService.changeFirstTimePin(request(FIRST_PIN, DOCUMENT, FIRST_PIN), "ip"),
                HttpStatus.UNPROCESSABLE_ENTITY, "WEAK_PIN");

        assertThat(pinRepository.findById(cardId).orElseThrow().isFirstTimeUsed()).isFalse();
    }

    @Test
    void duplicateCardIssuedEventIsIgnored() {
        listener.onCardIssued(issuedEvent(UUID.randomUUID()));

        assertThat(pinRepository.count()).isEqualTo(1);
        assertThat(auditRepository.findByCardIdOrderByAuditIdAsc(cardId)).hasSize(1);
    }

    private PinChangeRequest request(String firstPin, String document, String newPin) {
        return new PinChangeRequest(CARD_NUMBER, firstPin, document, newPin, newPin);
    }

    private String issuedEvent(UUID eventId) {
        return """
                {"eventId":"%s","eventType":"CardIssued","version":1,"occurredAt":"2026-12-05T10:00:00Z",
                 "correlationId":"c","payload":{"cardId":"%s","applicationId":"%s","customerId":"%s",
                 "cardNumberHash":"%s","documentNumberHash":"%s","firstTimePinHash":"%s",
                 "cardType":"VISA","maskedCardNumber":"XXXX-XXXX-XXXX-1111"}}
                """.formatted(eventId, cardId, UUID.randomUUID(), UUID.randomUUID(),
                hashing.hashCardNumber(CARD_NUMBER), hashing.hashDocumentNumber(DOCUMENT), encoder.encode(FIRST_PIN));
    }

    private static void assertError(Runnable call, HttpStatus status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(status);
            assertThat(ex.getErrorCode()).isEqualTo(code);
        });
    }
}
