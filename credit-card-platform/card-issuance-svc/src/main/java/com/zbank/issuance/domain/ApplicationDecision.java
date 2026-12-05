package com.zbank.issuance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One decision per application; its primary key also makes ApplicationScored handling idempotent. */
@Entity
@Table(name = "application_decision")
public class ApplicationDecision {

    @Id
    @Column(name = "application_id")
    private UUID applicationId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "credit_score", nullable = false)
    private int creditScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Decision decision;

    @Column(length = 200)
    private String reason;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    protected ApplicationDecision() {
    }

    public ApplicationDecision(UUID applicationId, UUID customerId, int creditScore, Decision decision,
                               String reason) {
        this.applicationId = applicationId;
        this.customerId = customerId;
        this.creditScore = creditScore;
        this.decision = decision;
        this.reason = reason;
        this.decidedAt = Instant.now();
    }

    public Decision getDecision() {
        return decision;
    }
}
