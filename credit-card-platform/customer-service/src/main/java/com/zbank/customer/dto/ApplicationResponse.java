package com.zbank.customer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CardType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApplicationResponse(
        UUID applicationId,
        UUID customerId,
        ApplicationStatus status,
        Integer creditScore,
        CardType cardType,
        BigDecimal creditLimit,
        String maskedCardNumber,
        String remarks,
        Instant submittedAt,
        Instant updatedAt) {
}
