package com.zbank.customer.dto;

import com.zbank.customer.domain.ApplicationStatus;

import java.time.Instant;
import java.util.UUID;

public record ApplicationResponse(
        UUID applicationId,
        UUID customerId,
        ApplicationStatus status,
        Instant submittedAt) {
}
