package com.zbank.customer.domain;

import com.zbank.customer.exception.InvalidStatusTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "credit_card_applications",
        indexes = {
                @Index(name = "idx_application_customer", columnList = "customer_id"),
                @Index(name = "idx_application_status", columnList = "status")
        })
public class CreditCardApplication {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ApplicationStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_type", length = 20)
    private CardType cardType;

    @Column(name = "credit_limit", precision = 15, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "masked_card_number", length = 19)
    private String maskedCardNumber;

    @Column(length = 250)
    private String remarks;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected CreditCardApplication() {
    }

    public CreditCardApplication(Customer customer) {
        this.id = UUID.randomUUID();
        this.customer = customer;
        this.status = ApplicationStatus.SUBMITTED;
    }

    /**
     * Moves the application to a new status, enforcing the state machine.
     *
     * @throws InvalidStatusTransitionException when the transition is not allowed
     */
    public void transitionTo(ApplicationStatus target, String remarks) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(id, status, target);
        }
        this.status = target;
        this.remarks = remarks;
    }

    public void approve(CardType cardType, BigDecimal creditLimit, String maskedCardNumber, String remarks) {
        transitionTo(ApplicationStatus.APPROVED, remarks);
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.maskedCardNumber = maskedCardNumber;
    }

    @PrePersist
    void onCreate() {
        this.submittedAt = Instant.now();
        this.updatedAt = this.submittedAt;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public Optional<CardType> getCardType() {
        return Optional.ofNullable(cardType);
    }

    public Optional<BigDecimal> getCreditLimit() {
        return Optional.ofNullable(creditLimit);
    }

    public Optional<String> getMaskedCardNumber() {
        return Optional.ofNullable(maskedCardNumber);
    }

    public Optional<String> getRemarks() {
        return Optional.ofNullable(remarks);
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
