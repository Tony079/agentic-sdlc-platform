package com.zbank.issuance.service;

import com.zbank.issuance.allocation.Allocation;
import com.zbank.issuance.allocation.AllocationPolicy;
import com.zbank.issuance.common.messaging.OutboxService;
import com.zbank.issuance.common.security.CryptoService;
import com.zbank.issuance.common.security.HashingService;
import com.zbank.issuance.domain.ApplicationDecision;
import com.zbank.issuance.domain.ApplicationDecisionRepository;
import com.zbank.issuance.domain.CardProductRepository;
import com.zbank.issuance.domain.CreditCard;
import com.zbank.issuance.domain.CreditCardRepository;
import com.zbank.issuance.domain.Decision;
import com.zbank.issuance.generator.CardNumberGenerator;
import com.zbank.issuance.generator.PinGenerator;
import com.zbank.issuance.messaging.Topics;
import com.zbank.issuance.messaging.events.ApplicationDecidedEvent;
import com.zbank.issuance.messaging.events.ApplicationScoredEvent;
import com.zbank.issuance.messaging.events.CardIssuedEvent;
import com.zbank.issuance.messaging.events.CardPinChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.stream.Stream;

@Service
public class IssuanceService {

    private static final Logger log = LoggerFactory.getLogger(IssuanceService.class);
    private static final int CARD_VALIDITY_YEARS = 5;
    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final AllocationPolicy allocationPolicy;
    private final CardProductRepository productRepository;
    private final ApplicationDecisionRepository decisionRepository;
    private final CreditCardRepository cardRepository;
    private final CardNumberGenerator cardNumberGenerator;
    private final PinGenerator pinGenerator;
    private final PasswordEncoder pinEncoder;
    private final HashingService hashingService;
    private final CryptoService cryptoService;
    private final OutboxService outboxService;
    private final boolean logDemoCredentials;

    public IssuanceService(AllocationPolicy allocationPolicy, CardProductRepository productRepository,
                           ApplicationDecisionRepository decisionRepository, CreditCardRepository cardRepository,
                           CardNumberGenerator cardNumberGenerator, PinGenerator pinGenerator,
                           PasswordEncoder pinEncoder, HashingService hashingService, CryptoService cryptoService,
                           OutboxService outboxService,
                           @Value("${issuance.demo.log-credentials:false}") boolean logDemoCredentials) {
        this.allocationPolicy = allocationPolicy;
        this.productRepository = productRepository;
        this.decisionRepository = decisionRepository;
        this.cardRepository = cardRepository;
        this.cardNumberGenerator = cardNumberGenerator;
        this.pinGenerator = pinGenerator;
        this.pinEncoder = pinEncoder;
        this.hashingService = hashingService;
        this.cryptoService = cryptoService;
        this.outboxService = outboxService;
        this.logDemoCredentials = logDemoCredentials;
    }

    /** Approves or declines a scored application; on approval generates the card number and first-time PIN. */
    @Transactional
    public void handleScoredApplication(ApplicationScoredEvent event) {
        if (decisionRepository.existsById(event.applicationId())) {
            log.info("Application {} already decided, ignoring", event.applicationId());
            return;
        }
        Allocation allocation = allocationPolicy.allocate(event.creditScore(),
                productRepository.findAllByOrderByMinScoreDesc());
        decisionRepository.save(new ApplicationDecision(event.applicationId(), event.customerId(),
                event.creditScore(), allocation.decision(), allocation.reason()));

        String maskedNumber = allocation.decision() == Decision.APPROVED
                ? issueCard(event, allocation).getMaskedNumber()
                : null;

        outboxService.enqueue(Topics.APPLICATION_DECIDED, event.applicationId().toString(),
                ApplicationDecidedEvent.TYPE, new ApplicationDecidedEvent(event.applicationId(),
                        allocation.decision().name(), allocation.cardType(), allocation.creditLimit(), maskedNumber,
                        allocation.reason()));
        log.info("Application {} decided {} (score {})", event.applicationId(), allocation.decision(),
                event.creditScore());
    }

    /** The first-time PIN was changed: the card becomes ACTIVE. */
    @Transactional
    public void handlePinChanged(CardPinChangedEvent event) {
        CreditCard card = cardRepository.findById(event.cardId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown card " + event.cardId()));
        if (card.activate()) {
            log.info("Card {} activated", card.getCardId());
        }
    }

    private CreditCard issueCard(ApplicationScoredEvent event, Allocation allocation) {
        String cardNumber = uniqueCardNumber(allocation.cardType());
        String firstTimePin = pinGenerator.generate();
        CreditCard card = cardRepository.save(new CreditCard(event.applicationId(), event.customerId(),
                cryptoService.encrypt(cardNumber), hashingService.hashCardNumber(cardNumber),
                CardNumberGenerator.mask(cardNumber), allocation.cardType(), allocation.creditLimit(),
                YearMonth.now().plusYears(CARD_VALIDITY_YEARS).atEndOfMonth()));

        outboxService.enqueue(Topics.CARD_ISSUED, card.getCardId().toString(), CardIssuedEvent.TYPE,
                new CardIssuedEvent(card.getCardId(), card.getApplicationId(), card.getCustomerId(),
                        card.getCardNumberHash(), event.documentNumberHash(), pinEncoder.encode(firstTimePin),
                        card.getCardType(), card.getMaskedNumber()));

        if (logDemoCredentials) {
            // Card/PIN delivery is out of scope. Demo only: never enable outside a local environment.
            log.warn("DEMO ONLY - card {} number={} firstTimePin={}", card.getCardId(), cardNumber, firstTimePin);
        }
        return card;
    }

    private String uniqueCardNumber(String cardType) {
        return Stream.generate(() -> cardNumberGenerator.generate(cardType))
                .limit(MAX_NUMBER_ATTEMPTS)
                .filter(number -> !cardRepository.existsByCardNumberHash(hashingService.hashCardNumber(number)))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Could not generate a unique card number"));
    }
}
