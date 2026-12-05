package com.zbank.cardsecurity.domain;

public enum AuditEventType {
    /** First-time PIN received from card issuance. */
    FIRST_PIN_ISSUED,
    /** Customer replaced the first-time PIN (the acceptance-criteria audit entry). */
    PIN_GENERATED,
    /** Wrong first-time PIN or document number. */
    PIN_CHANGE_FAILED,
    /** Too many failed attempts: card locked. */
    CARD_LOCKED,
    /** Attempt made while the card was locked. */
    PIN_CHANGE_BLOCKED
}
