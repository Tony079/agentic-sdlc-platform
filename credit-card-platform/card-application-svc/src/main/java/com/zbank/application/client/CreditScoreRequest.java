package com.zbank.application.client;

import java.math.BigDecimal;
import java.util.UUID;

public record CreditScoreRequest(UUID applicationId, UUID customerId, String customerRef, BigDecimal annualSalary,
                                 int existingCardsCount) {
}
