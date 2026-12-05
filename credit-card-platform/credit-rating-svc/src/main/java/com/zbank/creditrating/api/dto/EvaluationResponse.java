package com.zbank.creditrating.api.dto;

import com.zbank.creditrating.domain.ScoreSource;

import java.time.Instant;

public record EvaluationResponse(
        String customerRef,
        int score,
        ScoreSource source,
        String ruleApplied,
        Instant evaluatedAt) {
}
