package com.zbank.customer.event;

import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.domain.IdentityDocumentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published to {@code zbank.customer.created.v1}. Consumed by credit-rating-service, which needs the
 * salary and the number of cards already held. The identity document number is masked.
 */
public record CustomerCreatedEvent(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        UUID customerId,
        EmploymentType employmentType,
        BigDecimal annualSalary,
        int existingCardsCount,
        IdentityDocumentType documentType,
        String maskedDocumentNumber
) {
    public static final String EVENT_TYPE = "CustomerCreated";
    public static final int EVENT_VERSION = 1;
}
