package com.zbank.creditrating.rules;

import java.math.BigDecimal;

/** The customer facts the calculation rules look at. */
public record ScoringInput(BigDecimal annualSalary, int existingCardsCount) {
}
