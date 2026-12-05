package com.zbank.customer.dto;

import com.zbank.customer.domain.EmploymentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EmploymentDetailsRequest(
        @Schema(example = "SALARIED")
        @NotNull(message = "employmentType is required")
        EmploymentType employmentType,

        @Schema(example = "HCL Technologies")
        @Size(max = 100, message = "employerName must be at most 100 characters")
        String employerName,

        @Schema(example = "Senior Engineer")
        @Size(max = 60, message = "designation must be at most 60 characters")
        String designation,

        @Schema(example = "250000", description = "Annual salary in USD")
        @NotNull(message = "annualSalary is required")
        @PositiveOrZero(message = "annualSalary must be zero or positive")
        @DecimalMax(value = "100000000", message = "annualSalary is unrealistically high")
        @Digits(integer = 13, fraction = 2, message = "annualSalary must have at most 2 decimal places")
        BigDecimal annualSalary,

        @Schema(example = "1", description = "Number of credit cards already held")
        @NotNull(message = "existingCreditCards is required")
        @Min(value = 0, message = "existingCreditCards must be zero or positive")
        @Max(value = 25, message = "existingCreditCards must be at most 25")
        Integer existingCreditCards) {
}
