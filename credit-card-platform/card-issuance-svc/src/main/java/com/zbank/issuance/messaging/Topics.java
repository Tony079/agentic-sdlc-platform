package com.zbank.issuance.messaging;

public final class Topics {

    public static final String APPLICATION_SCORED = "application.scored.v1";
    public static final String APPLICATION_DECIDED = "card.application.decided.v1";
    public static final String CARD_ISSUED = "card.issued.v1";
    public static final String CARD_PIN_CHANGED = "card.pin.changed.v1";
    public static final String DLT_SUFFIX = ".DLT";

    private Topics() {
    }
}
