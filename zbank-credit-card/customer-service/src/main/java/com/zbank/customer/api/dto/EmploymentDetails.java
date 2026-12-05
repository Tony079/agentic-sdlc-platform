package com.zbank.customer.api.dto;

import com.zbank.customer.domain.EmploymentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EmploymentDetails(
        @NotNull
        EmploymentType employmentType,

        @Size(max = 100)
        String employerName,

        @NotNull @DecimalMin(value = "0.00") @Digits(integer = 13, fraction = 2)
        BigDecimal annualSalary,

        @NotNull @Min(0) @Max(20)
        Integer existingCardsCount
) {
}
