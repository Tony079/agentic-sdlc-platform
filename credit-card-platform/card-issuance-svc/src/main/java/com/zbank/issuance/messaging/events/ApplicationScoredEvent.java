package com.zbank.issuance.messaging.events;

import java.util.UUID;

/** Consumed from card-application-svc. */
public record ApplicationScoredEvent(
        UUID applicationId,
        UUID customerId,
        String documentNumberHash,
        int creditScore,
        String scoreSource) {
}
