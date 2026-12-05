package com.zbank.application.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.zbank.application.domain.EmploymentType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Optional;

public record EmploymentDetails(
        @NotNull(message = "employmentType is required")
        EmploymentType employmentType,

        @Size(max = 100, message = "employerName must be at most 100 characters")
        String employerName,

        @NotNull(message = "annualSalary is required")
        @PositiveOrZero(message = "annualSalary must be zero or positive")
        @Digits(integer = 12, fraction = 2, message = "annualSalary must have at most 12 digits and 2 decimals")
        BigDecimal annualSalary,

        @NotNull(message = "existingCardsCount is required")
        @PositiveOrZero(message = "existingCardsCount must be zero or positive")
        @Max(value = 50, message = "existingCardsCount must be 50 or less")
        Integer existingCardsCount) {

    private static final EnumSet<EmploymentType> NEEDS_EMPLOYER = EnumSet.of(EmploymentType.SALARIED);

    @JsonIgnore
    @AssertTrue(message = "employerName is required when employmentType is SALARIED")
    public boolean isEmployerNameValid() {
        return employmentType == null || !NEEDS_EMPLOYER.contains(employmentType)
                || Optional.ofNullable(employerName).filter(name -> !name.isBlank()).isPresent();
    }
}
