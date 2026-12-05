package com.zbank.creditrating.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Append-only record of every evaluation, including which rule produced the score. */
@Entity
@Table(name = "credit_score_history")
public class CreditScoreHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long historyId;

    @Column(name = "customer_ref", nullable = false, length = 64)
    private String customerRef;

    @Column(name = "application_id")
    private UUID applicationId;

    @Column(nullable = false)
    private int score;

    @Column(name = "rule_applied", nullable = false, length = 50)
    private String ruleApplied;

    @Column(name = "annual_salary", precision = 14, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "existing_cards_count")
    private Integer existingCardsCount;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    protected CreditScoreHistory() {
    }

    public CreditScoreHistory(String customerRef, UUID applicationId, int score, String ruleApplied,
                              BigDecimal annualSalary, Integer existingCardsCount) {
        this.customerRef = customerRef;
        this.applicationId = applicationId;
        this.score = score;
        this.ruleApplied = ruleApplied;
        this.annualSalary = annualSalary;
        this.existingCardsCount = existingCardsCount;
        this.evaluatedAt = Instant.now();
    }

    public String getCustomerRef() {
        return customerRef;
    }

    public UUID getApplicationId() {
        return applicationId;
    }

    public int getScore() {
        return score;
    }

    public String getRuleApplied() {
        return ruleApplied;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }
}
