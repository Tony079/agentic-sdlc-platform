package com.zbank.cardsecurity.api.dto;

import java.time.Instant;
import java.util.UUID;

public record PinChangeResponse(UUID cardId, String maskedCardNumber, String status, Instant changedAt) {
}
