package com.zbank.issuance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Allocation band: scores at or above min_score (and below the next band) get this outcome. */
@Entity
@Table(name = "card_product")
public class CardProduct {

    @Id
    @Column(name = "min_score")
    private int minScore;

    @Column(name = "card_type", length = 20)
    private String cardType;

    @Column(name = "credit_limit", precision = 12, scale = 2)
    private BigDecimal creditLimit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Decision decision;

    protected CardProduct() {
    }

    public CardProduct(int minScore, String cardType, BigDecimal creditLimit, Decision decision) {
        this.minScore = minScore;
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.decision = decision;
    }

    public int getMinScore() {
        return minScore;
    }

    public String getCardType() {
        return cardType;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public Decision getDecision() {
        return decision;
    }
}
