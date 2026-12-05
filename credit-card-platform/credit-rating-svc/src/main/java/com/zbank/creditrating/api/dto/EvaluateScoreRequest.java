package com.zbank.creditrating.api.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record EvaluateScoreRequest(
        @NotNull(message = "applicationId is required")
        UUID applicationId,

        @NotNull(message = "customerId is required")
        UUID customerId,

        @NotNull(message = "customerRef is required")
        @Pattern(regexp = "^[a-f0-9]{64}$", message = "customerRef must be a 64-character lowercase hex hash")
        String customerRef,

        @NotNull(message = "annualSalary is required")
        @PositiveOrZero(message = "annualSalary must be zero or positive")
        @Digits(integer = 12, fraction = 2, message = "annualSalary must have at most 12 digits and 2 decimals")
        BigDecimal annualSalary,

        @NotNull(message = "existingCardsCount is required")
        @PositiveOrZero(message = "existingCardsCount must be zero or positive")
        @Max(value = 50, message = "existingCardsCount must be 50 or less")
        Integer existingCardsCount) {
}
