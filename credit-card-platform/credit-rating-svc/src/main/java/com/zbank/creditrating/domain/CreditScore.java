package com.zbank.creditrating.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** Current credit score for a customer, keyed by the peppered hash of their identity document. */
@Entity
@Table(name = "credit_score")
public class CreditScore {

    @Id
    @Column(name = "customer_ref", length = 64)
    private String customerRef;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScoreSource source;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    protected CreditScore() {
    }

    public CreditScore(String customerRef, UUID customerId, int score, ScoreSource source) {
        this.customerRef = customerRef;
        this.customerId = customerId;
        this.score = score;
        this.source = source;
        this.updatedAt = Instant.now();
    }

    public void update(int newScore, ScoreSource newSource) {
        this.score = newScore;
        this.source = newSource;
        this.updatedAt = Instant.now();
    }

    public void linkCustomer(UUID id) {
        if (this.customerId == null && id != null) {
            this.customerId = id;
            this.updatedAt = Instant.now();
        }
    }

    public String getCustomerRef() {
        return customerRef;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public int getScore() {
        return score;
    }

    public ScoreSource getSource() {
        return source;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
