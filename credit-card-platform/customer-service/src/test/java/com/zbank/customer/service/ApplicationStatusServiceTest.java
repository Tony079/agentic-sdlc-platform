package com.zbank.customer.service;

import com.zbank.customer.TestData;
import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CardType;
import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.CreditScoreSource;
import com.zbank.customer.event.CardDecision;
import com.zbank.customer.event.CardDecisionEvent;
import com.zbank.customer.event.CreditScoreUpdatedEvent;
import com.zbank.customer.exception.InvalidStatusTransitionException;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.mapper.CustomerMapper;
import com.zbank.customer.repository.CreditCardApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ApplicationStatusServiceTest {

    @Mock
    private CreditCardApplicationRepository applicationRepository;

    private ApplicationStatusService service;
    private CreditCardApplication application;

    @BeforeEach
    void setUp() {
        service = new ApplicationStatusService(applicationRepository);
        application = new CreditCardApplication(CustomerMapper.toCustomer(TestData.validRequest()));
        lenient().when(applicationRepository.findWithCustomerById(application.getId()))
                .thenReturn(Optional.of(application));
    }

    @Test
    void creditScoreIsStoredOnCustomerAndApplicationIsCreditChecked() {
        service.applyCreditScore(scoreEvent(500));

        assertThat(application.getCustomer().getCreditScore()).contains(500);
        assertThat(application.getCustomer().getCreditScoreSource()).contains(CreditScoreSource.CALCULATED);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.CREDIT_CHECKED);
    }

    @Test
    void duplicateCreditScoreEventIsIdempotent() {
        service.applyCreditScore(scoreEvent(500));
        service.applyCreditScore(scoreEvent(500));

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.CREDIT_CHECKED);
    }

    @Test
    void negativeCreditScoreIsRejected() {
        assertThatThrownBy(() -> service.applyCreditScore(scoreEvent(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unknownApplicationIsReported() {
        var event = new CreditScoreUpdatedEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 300,
                CreditScoreSource.BUREAU, Instant.now());

        assertThatThrownBy(() -> service.applyCreditScore(event)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void approvedDecisionAllocatesCard() {
        service.applyCreditScore(scoreEvent(500));

        service.applyCardDecision(decision(CardDecision.APPROVED, CardType.PLATINUM, new BigDecimal("40000")));

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(application.getCardType()).contains(CardType.PLATINUM);
        assertThat(application.getCreditLimit()).contains(new BigDecimal("40000"));
        assertThat(application.getMaskedCardNumber()).contains("**** **** **** 1234");
    }

    @Test
    void additionalDocumentsDecisionIsRecorded() {
        service.applyCreditScore(scoreEvent(50));

        service.applyCardDecision(decision(CardDecision.ADDITIONAL_DOCUMENTS_REQUIRED, null, null));

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED);
        assertThat(application.getCardType()).isEmpty();
    }

    @Test
    void decisionBeforeCreditScoreFailsSoKafkaCanRetry() {
        assertThatThrownBy(() -> service.applyCardDecision(
                decision(CardDecision.APPROVED, CardType.GOLD, new BigDecimal("20000"))))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void duplicateDecisionIsIgnored() {
        service.applyCreditScore(scoreEvent(300));
        CardDecisionEvent approved = decision(CardDecision.APPROVED, CardType.GOLD, new BigDecimal("20000"));
        service.applyCardDecision(approved);

        service.applyCardDecision(approved);

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
    }

    private CreditScoreUpdatedEvent scoreEvent(int score) {
        return new CreditScoreUpdatedEvent(UUID.randomUUID(), application.getId(),
                application.getCustomer().getId(), score, CreditScoreSource.CALCULATED, Instant.now());
    }

    private CardDecisionEvent decision(CardDecision decision, CardType type, BigDecimal limit) {
        return new CardDecisionEvent(UUID.randomUUID(), application.getId(), application.getCustomer().getId(),
                decision, type, limit, type == null ? null : "**** **** **** 1234", "rule based", Instant.now());
    }
}
