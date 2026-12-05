package com.zbank.application.messaging.events;

import java.util.UUID;

/** Published when the credit score is known. Consumed by card-issuance-svc. */
public record ApplicationScoredEvent(
        UUID applicationId,
        UUID customerId,
        String documentNumberHash,
        int creditScore,
        String scoreSource) {

    public static final String TYPE = "ApplicationScored";
}
