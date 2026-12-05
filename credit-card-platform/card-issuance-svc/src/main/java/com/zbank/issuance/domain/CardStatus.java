package com.zbank.issuance.domain;

/** ISSUED when generated; ACTIVE once the customer has replaced the first-time PIN. */
public enum CardStatus {
    ISSUED,
    ACTIVE,
    BLOCKED
}
