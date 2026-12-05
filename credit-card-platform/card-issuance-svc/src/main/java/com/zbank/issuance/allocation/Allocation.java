package com.zbank.issuance.allocation;

import com.zbank.issuance.domain.Decision;

import java.math.BigDecimal;

public record Allocation(Decision decision, String cardType, BigDecimal creditLimit, String reason) {
}
