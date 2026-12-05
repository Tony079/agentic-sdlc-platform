package com.zbank.customer.outbox;

public enum OutboxStatus {
    /** Stored with the business data, not yet confirmed by Kafka. */
    PENDING,
    /** Kafka acknowledged the message. */
    SENT
}
