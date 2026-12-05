package com.zbank.application.messaging.events;

import java.math.BigDecimal;
import java.util.UUID;

/** Published by card-issuance-svc with the final decision. */
public record ApplicationDecidedEvent(
        UUID applicationId,
        String decision,
        String cardType,
        BigDecimal creditLimit,
        String maskedCardNumber,
        String reason) {

    public static final String TYPE = "ApplicationDecided";
}
