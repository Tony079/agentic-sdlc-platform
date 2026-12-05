package com.zbank.cardsecurity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pin_audit")
public class PinAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long auditId;

    @Column(name = "card_id", nullable = false)
    private UUID cardId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private AuditEventType eventType;

    @Column(length = 200)
    private String reason;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PinAudit() {
    }

    public PinAudit(UUID cardId, UUID customerId, AuditEventType eventType, String reason, String clientIp) {
        this.cardId = cardId;
        this.customerId = customerId;
        this.eventType = eventType;
        this.reason = reason;
        this.clientIp = clientIp;
        this.createdAt = Instant.now();
    }

    public Long getAuditId() {
        return auditId;
    }

    public UUID getCardId() {
        return cardId;
    }

    public AuditEventType getEventType() {
        return eventType;
    }

    public String getReason() {
        return reason;
    }

    public String getClientIp() {
        return clientIp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
