package com.zbank.customer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "customers",
        uniqueConstraints = @UniqueConstraint(name = "uk_customer_document",
                columnNames = {"document_type", "document_number"}),
        indexes = @Index(name = "idx_customer_email", columnList = "email"))
public class Customer {

    @Id
    private UUID id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "mobile_number", nullable = false, length = 15)
    private String mobileNumber;

    @Column(nullable = false, length = 250)
    private String address;

    @Embedded
    private Employment employment;

    @Embedded
    private IdentityDocument identityDocument;

    @Column(name = "credit_score")
    private Integer creditScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "credit_score_source", length = 20)
    private CreditScoreSource creditScoreSource;

    @Column(name = "credit_score_updated_at")
    private Instant creditScoreUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Customer() {
    }

    public Customer(String firstName, String lastName, LocalDate dateOfBirth, String email,
                    String mobileNumber, String address, Employment employment,
                    IdentityDocument identityDocument) {
        this.id = UUID.randomUUID();
        this.firstName = firstName;
        this.lastName = lastName;
        this.dateOfBirth = dateOfBirth;
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.address = address;
        this.employment = employment;
        this.identityDocument = identityDocument;
    }

    /** Refreshes contact and employment details when an existing customer re-applies. */
    public void refreshProfile(String email, String mobileNumber, String address, Employment employment) {
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.address = address;
        this.employment = employment;
    }

    public void updateCreditScore(int score, CreditScoreSource source, Instant at) {
        this.creditScore = score;
        this.creditScoreSource = source;
        this.creditScoreUpdatedAt = at;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public UUID getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getAddress() {
        return address;
    }

    public Employment getEmployment() {
        return employment;
    }

    public IdentityDocument getIdentityDocument() {
        return identityDocument;
    }

    public Optional<Integer> getCreditScore() {
        return Optional.ofNullable(creditScore);
    }

    public Optional<CreditScoreSource> getCreditScoreSource() {
        return Optional.ofNullable(creditScoreSource);
    }

    public Optional<Instant> getCreditScoreUpdatedAt() {
        return Optional.ofNullable(creditScoreUpdatedAt);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
