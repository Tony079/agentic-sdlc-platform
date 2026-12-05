package com.zbank.issuance.messaging.events;

import java.math.BigDecimal;
import java.util.UUID;

/** Published for card-application-svc. */
public record ApplicationDecidedEvent(
        UUID applicationId,
        String decision,
        String cardType,
        BigDecimal creditLimit,
        String maskedCardNumber,
        String reason) {

    public static final String TYPE = "ApplicationDecided";
}
