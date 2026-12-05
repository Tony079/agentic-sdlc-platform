package com.zbank.application.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.zbank.application.domain.ApplicationStatus;
import com.zbank.application.domain.CardApplication;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApplicationResponse(
        UUID applicationId,
        UUID customerId,
        ApplicationStatus status,
        Integer creditScore,
        String cardType,
        BigDecimal creditLimit,
        String maskedCardNumber,
        String decisionReason,
        Instant createdAt,
        Instant updatedAt) {

    public static ApplicationResponse from(CardApplication application) {
        return new ApplicationResponse(application.getApplicationId(), application.getCustomerId(),
                application.getStatus(), application.getCreditScore(), application.getCardType(),
                application.getCreditLimit(), application.getMaskedCardNumber(), application.getDecisionReason(),
                application.getCreatedAt(), application.getUpdatedAt());
    }
}
