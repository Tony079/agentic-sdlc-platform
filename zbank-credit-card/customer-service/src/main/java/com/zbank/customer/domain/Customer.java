package com.zbank.customer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customer", uniqueConstraints = {
        @UniqueConstraint(name = "uk_customer_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_customer_document", columnNames = {"document_type", "document_number"})
})
public class Customer {

    @Id
    private UUID id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false, length = 120)
    private String email;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 250)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType;

    @Column(name = "employer_name", length = 100)
    private String employerName;

    @Column(name = "annual_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "existing_cards_count", nullable = false)
    private int existingCardsCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 20)
    private IdentityDocumentType documentType;

    @Column(name = "document_number", nullable = false, length = 30)
    private String documentNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CustomerStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected Customer() {
        // for JPA
    }

    private Customer(Builder b) {
        this.id = b.id;
        this.firstName = b.firstName;
        this.lastName = b.lastName;
        this.dateOfBirth = b.dateOfBirth;
        this.email = b.email;
        this.phone = b.phone;
        this.address = b.address;
        this.employmentType = b.employmentType;
        this.employerName = b.employerName;
        this.annualSalary = b.annualSalary;
        this.existingCardsCount = b.existingCardsCount;
        this.documentType = b.documentType;
        this.documentNumber = b.documentNumber;
        this.status = b.status;
        this.createdAt = b.createdAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public UUID getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public EmploymentType getEmploymentType() { return employmentType; }
    public String getEmployerName() { return employerName; }
    public BigDecimal getAnnualSalary() { return annualSalary; }
    public int getExistingCardsCount() { return existingCardsCount; }
    public IdentityDocumentType getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public CustomerStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public static final class Builder {
        private UUID id;
        private String firstName;
        private String lastName;
        private LocalDate dateOfBirth;
        private String email;
        private String phone;
        private String address;
        private EmploymentType employmentType;
        private String employerName;
        private BigDecimal annualSalary;
        private int existingCardsCount;
        private IdentityDocumentType documentType;
        private String documentNumber;
        private CustomerStatus status;
        private Instant createdAt;

        private Builder() {
        }

        public Builder id(UUID v) { this.id = v; return this; }
        public Builder firstName(String v) { this.firstName = v; return this; }
        public Builder lastName(String v) { this.lastName = v; return this; }
        public Builder dateOfBirth(LocalDate v) { this.dateOfBirth = v; return this; }
        public Builder email(String v) { this.email = v; return this; }
        public Builder phone(String v) { this.phone = v; return this; }
        public Builder address(String v) { this.address = v; return this; }
        public Builder employmentType(EmploymentType v) { this.employmentType = v; return this; }
        public Builder employerName(String v) { this.employerName = v; return this; }
        public Builder annualSalary(BigDecimal v) { this.annualSalary = v; return this; }
        public Builder existingCardsCount(int v) { this.existingCardsCount = v; return this; }
        public Builder documentType(IdentityDocumentType v) { this.documentType = v; return this; }
        public Builder documentNumber(String v) { this.documentNumber = v; return this; }
        public Builder status(CustomerStatus v) { this.status = v; return this; }
        public Builder createdAt(Instant v) { this.createdAt = v; return this; }

        public Customer build() {
            return new Customer(this);
        }
    }
}
