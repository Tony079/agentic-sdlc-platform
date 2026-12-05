package com.zbank.customer.service;

import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.event.CardDecision;
import com.zbank.customer.event.CardDecisionEvent;
import com.zbank.customer.event.CreditScoreUpdatedEvent;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.repository.CreditCardApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Applies events coming back from downstream services to the customer and application.
 * All handlers are idempotent: a re-delivered event that was already applied is ignored.
 */
@Service
public class ApplicationStatusService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationStatusService.class);

    private final CreditCardApplicationRepository applicationRepository;

    public ApplicationStatusService(CreditCardApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    /** Acceptance criteria: "On providing valid customer information, update the customer credit score". */
    @Transactional
    public void applyCreditScore(CreditScoreUpdatedEvent event) {
        validateCreditScore(event);
        CreditCardApplication application = loadApplication(event.applicationId());

        application.getCustomer().updateCreditScore(event.creditScore(), event.source(),
                Optional.ofNullable(event.occurredAt()).orElseGet(Instant::now));

        if (application.getStatus() == ApplicationStatus.SUBMITTED) {
            application.transitionTo(ApplicationStatus.CREDIT_CHECKED,
                    "Credit score " + event.creditScore() + " (" + event.source() + ")");
            log.info("Application {} credit checked, score {}", application.getId(), event.creditScore());
        } else {
            log.info("Application {} already in status {}, credit score refreshed only",
                    application.getId(), application.getStatus());
        }
    }

    /** Reflects the approve / reject decision taken by the Card Service. */
    @Transactional
    public void applyCardDecision(CardDecisionEvent event) {
        if (event.decision() == null) {
            throw new IllegalArgumentException("Card decision is missing for application " + event.applicationId());
        }
        CreditCardApplication application = loadApplication(event.applicationId());
        ApplicationStatus target = event.decision().toApplicationStatus();

        if (application.getStatus() == target) {
            log.info("Duplicate decision {} for application {} ignored", target, application.getId());
            return;
        }
        // Throws InvalidStatusTransitionException if the credit score has not been applied yet;
        // the Kafka error handler retries with back-off so out-of-order delivery heals itself.
        if (event.decision() == CardDecision.APPROVED) {
            application.approve(event.cardType(), event.creditLimit(), event.maskedCardNumber(), event.reason());
        } else {
            application.transitionTo(target, event.reason());
        }
        log.info("Application {} moved to {}", application.getId(), target);
    }

    private CreditCardApplication loadApplication(UUID applicationId) {
        return applicationRepository.findWithCustomerById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application", applicationId));
    }

    private static void validateCreditScore(CreditScoreUpdatedEvent event) {
        boolean invalid = Optional.ofNullable(event.creditScore()).map(score -> score < 0).orElse(true)
                || event.source() == null;
        if (invalid) {
            throw new IllegalArgumentException("Invalid credit score event for application " + event.applicationId());
        }
    }
}
