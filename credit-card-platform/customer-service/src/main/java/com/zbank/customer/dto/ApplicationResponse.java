package com.zbank.customer.dto;

import com.zbank.customer.domain.ApplicationStatus;

import java.time.Instant;

public record ApplicationResponse(
        Long applicationId,
        Long customerId,
        ApplicationStatus status,
        Instant submittedAt) {
}
