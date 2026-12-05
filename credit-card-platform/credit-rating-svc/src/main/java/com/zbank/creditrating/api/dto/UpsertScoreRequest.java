package com.zbank.creditrating.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Records a score that is already known (e.g. from a credit bureau). */
public record UpsertScoreRequest(
        @NotNull(message = "score is required")
        @Min(value = 1, message = "score must be between 1 and 900")
        @Max(value = 900, message = "score must be between 1 and 900")
        Integer score,

        UUID customerId) {
}
