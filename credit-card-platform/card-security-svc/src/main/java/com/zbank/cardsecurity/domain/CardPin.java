package com.zbank.cardsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** PIN credentials for one card. The PIN is stored only as a BCrypt hash. */
@Entity
@Table(name = "card_pin")
public class CardPin {

    @Id
    @Column(name = "card_id")
    private UUID cardId;

    @Column(name = "card_number_hash", nullable = false, length = 64)
    private String cardNumberHash;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "document_number_hash", nullable = false, length = 64)
    private String documentNumberHash;

    @Column(name = "masked_number", nullable = false, length = 19)
    private String maskedNumber;

    @Column(name = "pin_hash", nullable = false, length = 100)
    private String pinHash;

    @Column(name = "first_time_used", nullable = false)
    private boolean firstTimeUsed;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Version
    private int version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CardPin() {
    }

    public CardPin(UUID cardId, String cardNumberHash, UUID customerId, String documentNumberHash,
                   String maskedNumber, String firstTimePinHash) {
        this.cardId = cardId;
        this.cardNumberHash = cardNumberHash;
        this.customerId = customerId;
        this.documentNumberHash = documentNumberHash;
        this.maskedNumber = maskedNumber;
        this.pinHash = firstTimePinHash;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Clears an expired lock so the customer gets a fresh set of attempts. */
    public void releaseExpiredLock(Instant now) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            lockedUntil = null;
            failedAttempts = 0;
            updatedAt = now;
        }
    }

    /** Returns true if this failure locked the card. */
    public boolean registerFailure(int maxAttempts, Duration lockDuration, Instant now) {
        failedAttempts++;
        updatedAt = now;
        if (failedAttempts >= maxAttempts) {
            lockedUntil = now.plus(lockDuration);
            return true;
        }
        return false;
    }

    public void replacePin(String newPinHash, Instant now) {
        pinHash = newPinHash;
        firstTimeUsed = true;
        failedAttempts = 0;
        lockedUntil = null;
        updatedAt = now;
    }

    public UUID getCardId() {
        return cardId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getDocumentNumberHash() {
        return documentNumberHash;
    }

    public String getMaskedNumber() {
        return maskedNumber;
    }

    public String getPinHash() {
        return pinHash;
    }

    public boolean isFirstTimeUsed() {
        return firstTimeUsed;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
