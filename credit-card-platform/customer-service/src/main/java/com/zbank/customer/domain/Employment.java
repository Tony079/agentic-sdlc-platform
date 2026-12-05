package com.zbank.customer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;

@Embeddable
public class Employment {

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 30)
    private EmploymentType employmentType;

    @Column(name = "employer_name", length = 100)
    private String employerName;

    @Column(name = "designation", length = 60)
    private String designation;

    @Column(name = "annual_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "existing_credit_cards", nullable = false)
    private int existingCreditCards;

    protected Employment() {
    }

    public Employment(EmploymentType employmentType, String employerName, String designation,
                      BigDecimal annualSalary, int existingCreditCards) {
        this.employmentType = employmentType;
        this.employerName = employerName;
        this.designation = designation;
        this.annualSalary = annualSalary;
        this.existingCreditCards = existingCreditCards;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public String getEmployerName() {
        return employerName;
    }

    public String getDesignation() {
        return designation;
    }

    public BigDecimal getAnnualSalary() {
        return annualSalary;
    }

    public int getExistingCreditCards() {
        return existingCreditCards;
    }
}
