package com.zbank.cardsecurity.service;

import com.zbank.cardsecurity.api.dto.PinAuditResponse;
import com.zbank.cardsecurity.api.dto.PinChangeRequest;
import com.zbank.cardsecurity.api.dto.PinChangeResponse;
import com.zbank.cardsecurity.common.messaging.OutboxService;
import com.zbank.cardsecurity.common.security.HashingService;
import com.zbank.cardsecurity.common.web.BusinessException;
import com.zbank.cardsecurity.domain.AuditEventType;
import com.zbank.cardsecurity.domain.CardPin;
import com.zbank.cardsecurity.domain.CardPinRepository;
import com.zbank.cardsecurity.domain.PinAudit;
import com.zbank.cardsecurity.domain.PinAuditRepository;
import com.zbank.cardsecurity.messaging.Topics;
import com.zbank.cardsecurity.messaging.events.CardIssuedEvent;
import com.zbank.cardsecurity.messaging.events.CardPinChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PinService {

    private static final Logger log = LoggerFactory.getLogger(PinService.class);
    private static final String INVALID_CREDENTIALS = "Card number, first-time PIN or document number is incorrect";

    private final CardPinRepository pinRepository;
    private final PinAuditRepository auditRepository;
    private final PasswordEncoder pinEncoder;
    private final HashingService hashingService;
    private final OutboxService outboxService;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration lockDuration;
    private final String dummyHash;

    public PinService(CardPinRepository pinRepository, PinAuditRepository auditRepository,
                      PasswordEncoder pinEncoder, HashingService hashingService, OutboxService outboxService,
                      @Value("${security.pin.max-attempts:3}") int maxAttempts,
                      @Value("${security.pin.lock-duration:24h}") Duration lockDuration) {
        this.pinRepository = pinRepository;
        this.auditRepository = auditRepository;
        this.pinEncoder = pinEncoder;
        this.hashingService = hashingService;
        this.outboxService = outboxService;
        this.clock = Clock.systemUTC();
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
        this.dummyHash = pinEncoder.encode("0000");
    }

    /** Stores the first-time PIN of a newly issued card (from card.issued.v1). Idempotent per card. */
    @Transactional
    public void registerIssuedCard(CardIssuedEvent event) {
        if (pinRepository.existsById(event.cardId())) {
            log.info("Card {} already registered, ignoring", event.cardId());
            return;
        }
        pinRepository.save(new CardPin(event.cardId(), event.cardNumberHash(), event.customerId(),
                event.documentNumberHash(), event.maskedCardNumber(), event.firstTimePinHash()));
        audit(event.cardId(), event.customerId(), AuditEventType.FIRST_PIN_ISSUED, null, null);
    }

    /**
     * First-time login. Failed attempts and audit rows are committed even though the call fails,
     * hence noRollbackFor.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public PinChangeResponse changeFirstTimePin(PinChangeRequest request, String clientIp) {
        Instant now = clock.instant();
        CardPin card = pinRepository.findByCardNumberHash(hashingService.hashCardNumber(request.cardNumber()))
                .orElseThrow(() -> {
                    pinEncoder.matches(request.firstTimePin(), dummyHash); // same timing as a real check
                    return invalidCredentials();
                });

        card.releaseExpiredLock(now);
        if (card.isLocked(now)) {
            audit(card, AuditEventType.PIN_CHANGE_BLOCKED, "Attempt while locked", clientIp);
            throw locked();
        }
        if (card.isFirstTimeUsed()) {
            throw new BusinessException(HttpStatus.CONFLICT, "PIN_ALREADY_CHANGED",
                    "The first-time PIN has already been changed for this card");
        }
        if (!credentialsMatch(card, request)) {
            handleFailure(card, now, clientIp);
        }
        PinPolicy.violation(request.newPin(), request.firstTimePin()).ifPresent(message -> {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "WEAK_PIN", message);
        });

        card.replacePin(pinEncoder.encode(request.newPin()), now);
        audit(card, AuditEventType.PIN_GENERATED, null, clientIp);
        outboxService.enqueue(Topics.CARD_PIN_CHANGED, card.getCardId().toString(), CardPinChangedEvent.TYPE,
                new CardPinChangedEvent(card.getCardId(), card.getCustomerId(),
                        AuditEventType.PIN_GENERATED.name(), now));
        log.info("First-time PIN changed for card {}", card.getCardId());
        return new PinChangeResponse(card.getCardId(), card.getMaskedNumber(),
                AuditEventType.PIN_GENERATED.name(), now);
    }

    @Transactional(readOnly = true)
    public List<PinAuditResponse> auditTrail(UUID cardId) {
        if (!pinRepository.existsById(cardId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "CARD_NOT_FOUND", "Card " + cardId + " not found");
        }
        return auditRepository.findByCardIdOrderByAuditIdAsc(cardId).stream().map(PinAuditResponse::from).toList();
    }

    private boolean credentialsMatch(CardPin card, PinChangeRequest request) {
        boolean pinOk = pinEncoder.matches(request.firstTimePin(), card.getPinHash());
        boolean documentOk = MessageDigest.isEqual(
                hashingService.hashDocumentNumber(request.documentNumber()).getBytes(StandardCharsets.UTF_8),
                card.getDocumentNumberHash().getBytes(StandardCharsets.UTF_8));
        return pinOk && documentOk;
    }

    private void handleFailure(CardPin card, Instant now, String clientIp) {
        boolean lockedNow = card.registerFailure(maxAttempts, lockDuration, now);
        audit(card, AuditEventType.PIN_CHANGE_FAILED, "Invalid first-time PIN or document number", clientIp);
        if (lockedNow) {
            audit(card, AuditEventType.CARD_LOCKED, maxAttempts + " failed attempts", clientIp);
            throw locked();
        }
        int remaining = maxAttempts - card.getFailedAttempts();
        throw new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                INVALID_CREDENTIALS + ". Attempts remaining: " + remaining);
    }

    private void audit(CardPin card, AuditEventType type, String reason, String clientIp) {
        audit(card.getCardId(), card.getCustomerId(), type, reason, clientIp);
    }

    private void audit(UUID cardId, UUID customerId, AuditEventType type, String reason, String clientIp) {
        auditRepository.save(new PinAudit(cardId, customerId, type, reason, clientIp));
    }

    private static BusinessException invalidCredentials() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", INVALID_CREDENTIALS);
    }

    private static BusinessException locked() {
        return new BusinessException(HttpStatus.LOCKED, "CARD_LOCKED",
                "Too many failed attempts. The card is temporarily locked");
    }
}
