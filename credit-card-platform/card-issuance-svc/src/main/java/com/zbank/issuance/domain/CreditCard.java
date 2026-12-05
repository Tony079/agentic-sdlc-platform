package com.zbank.issuance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "credit_card")
public class CreditCard {

    @Id
    @Column(name = "card_id")
    private UUID cardId;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "card_number_enc", nullable = false, length = 256)
    private String cardNumberEnc;

    @Column(name = "card_number_hash", nullable = false, length = 64)
    private String cardNumberHash;

    @Column(name = "masked_number", nullable = false, length = 19)
    private String maskedNumber;

    @Column(name = "card_type", nullable = false, length = 20)
    private String cardType;

    @Column(name = "credit_limit", nullable = false, precision = 12, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CardStatus status;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Version
    private int version;

    protected CreditCard() {
    }

    public CreditCard(UUID applicationId, UUID customerId, String cardNumberEnc, String cardNumberHash,
                      String maskedNumber, String cardType, BigDecimal creditLimit, LocalDate expiryDate) {
        this.cardId = UUID.randomUUID();
        this.applicationId = applicationId;
        this.customerId = customerId;
        this.cardNumberEnc = cardNumberEnc;
        this.cardNumberHash = cardNumberHash;
        this.maskedNumber = maskedNumber;
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.expiryDate = expiryDate;
        this.status = CardStatus.ISSUED;
        this.issuedAt = Instant.now();
    }

    /** Returns true if the card changed state. */
    public boolean activate() {
        if (status != CardStatus.ISSUED) {
            return false;
        }
        status = CardStatus.ACTIVE;
        activatedAt = Instant.now();
        return true;
    }

    public UUID getCardId() {
        return cardId;
    }

    public UUID getApplicationId() {
        return applicationId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getCardNumberHash() {
        return cardNumberHash;
    }

    public String getMaskedNumber() {
        return maskedNumber;
    }

    public String getCardType() {
        return cardType;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public CardStatus getStatus() {
        return status;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }
}
