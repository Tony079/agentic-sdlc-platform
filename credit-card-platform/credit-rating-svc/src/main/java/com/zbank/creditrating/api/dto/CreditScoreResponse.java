package com.zbank.creditrating.api.dto;

import com.zbank.creditrating.domain.CreditScore;
import com.zbank.creditrating.domain.ScoreSource;

import java.time.Instant;

public record CreditScoreResponse(
        String customerRef,
        int score,
        ScoreSource source,
        Instant updatedAt) {

    public static CreditScoreResponse from(CreditScore entity) {
        return new CreditScoreResponse(entity.getCustomerRef(), entity.getScore(), entity.getSource(),
                entity.getUpdatedAt());
    }
}
