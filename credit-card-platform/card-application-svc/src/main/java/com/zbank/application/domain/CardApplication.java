package com.zbank.application.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "card_application")
public class CardApplication {

    @Id
    @Column(name = "application_id")
    private UUID applicationId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ApplicationStatus status;

    @Column(name = "credit_score")
    private Integer creditScore;

    @Column(name = "card_type", length = 20)
    private String cardType;

    @Column(name = "credit_limit", precision = 12, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "masked_card_number", length = 19)
    private String maskedCardNumber;

    @Column(name = "decision_reason", length = 200)
    private String decisionReason;

    @Version
    private int version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CardApplication() {
    }

    public CardApplication(UUID customerId) {
        this.applicationId = UUID.randomUUID();
        this.customerId = customerId;
        this.status = ApplicationStatus.SUBMITTED;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void markScored(int score) {
        requireStatus(ApplicationStatus.SUBMITTED);
        this.creditScore = score;
        this.status = ApplicationStatus.SCORED;
        this.updatedAt = Instant.now();
    }

    public void decide(ApplicationStatus decision, String cardType, BigDecimal creditLimit, String maskedCardNumber,
                       String reason) {
        if (!decision.isFinal()) {
            throw new IllegalArgumentException("Not a final decision: " + decision);
        }
        requireStatus(ApplicationStatus.SCORED);
        this.status = decision;
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.maskedCardNumber = maskedCardNumber;
        this.decisionReason = reason;
        this.updatedAt = Instant.now();
    }

    private void requireStatus(ApplicationStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Application " + applicationId + " is " + status + ", expected " + expected);
        }
    }

    public UUID getApplicationId() {
        return applicationId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public String getCardType() {
        return cardType;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public String getMaskedCardNumber() {
        return maskedCardNumber;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
