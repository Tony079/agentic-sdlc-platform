package com.zbank.customer.event;

import com.zbank.customer.domain.CreditScoreSource;

import java.time.Instant;
import java.util.UUID;

/** Consumed from {@code zbank.credit.score-updated}, published by the Credit Rating Service. */
public record CreditScoreUpdatedEvent(
        UUID eventId,
        UUID applicationId,
        UUID customerId,
        Integer creditScore,
        CreditScoreSource source,
        Instant occurredAt) {
}
