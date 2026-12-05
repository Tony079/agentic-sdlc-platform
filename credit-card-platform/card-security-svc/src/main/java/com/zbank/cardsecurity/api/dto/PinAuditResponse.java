package com.zbank.cardsecurity.api.dto;

import com.zbank.cardsecurity.domain.AuditEventType;
import com.zbank.cardsecurity.domain.PinAudit;

import java.time.Instant;

public record PinAuditResponse(Long auditId, AuditEventType eventType, String reason, String clientIp,
                               Instant createdAt) {

    public static PinAuditResponse from(PinAudit audit) {
        return new PinAuditResponse(audit.getAuditId(), audit.getEventType(), audit.getReason(),
                audit.getClientIp(), audit.getCreatedAt());
    }
}
