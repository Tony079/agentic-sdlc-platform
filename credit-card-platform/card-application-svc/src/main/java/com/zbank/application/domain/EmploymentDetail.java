package com.zbank.application.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "employment_detail")
public class EmploymentDetail {

    @Id
    @Column(name = "employment_id")
    private UUID employmentId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType;

    @Column(name = "employer_name", length = 100)
    private String employerName;

    @Column(name = "annual_salary", nullable = false, precision = 14, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "existing_cards_count", nullable = false)
    private int existingCardsCount;

    protected EmploymentDetail() {
    }

    public EmploymentDetail(UUID customerId, EmploymentType employmentType, String employerName,
                            BigDecimal annualSalary, int existingCardsCount) {
        this.employmentId = UUID.randomUUID();
        this.customerId = customerId;
        this.employmentType = employmentType;
        this.employerName = employerName;
        this.annualSalary = annualSalary;
        this.existingCardsCount = existingCardsCount;
    }

    public BigDecimal getAnnualSalary() {
        return annualSalary;
    }

    public int getExistingCardsCount() {
        return existingCardsCount;
    }
}
