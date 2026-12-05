package com.zbank.creditrating.api.dto;

import com.zbank.creditrating.domain.CreditScoreHistory;

import java.time.Instant;
import java.util.UUID;

public record ScoreHistoryResponse(UUID applicationId, int score, String ruleApplied, Instant evaluatedAt) {

    public static ScoreHistoryResponse from(CreditScoreHistory entity) {
        return new ScoreHistoryResponse(entity.getApplicationId(), entity.getScore(), entity.getRuleApplied(),
                entity.getEvaluatedAt());
    }
}
