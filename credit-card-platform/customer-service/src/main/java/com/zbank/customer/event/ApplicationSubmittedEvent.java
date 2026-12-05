package com.zbank.customer.event;

import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.domain.EmploymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published to {@code zbank.customer.application-submitted}.
 * Consumed by the Credit Rating Service (to compute the score) and the Card Service
 * (which keeps the identity document to verify the first-time PIN change).
 */
public record ApplicationSubmittedEvent(
        UUID eventId,
        Long applicationId,
        Long customerId,
        String customerName,
        EmploymentType employmentType,
        BigDecimal annualSalary,
        int existingCreditCards,
        DocumentType documentType,
        String documentNumber,
        Instant occurredAt) {
}
