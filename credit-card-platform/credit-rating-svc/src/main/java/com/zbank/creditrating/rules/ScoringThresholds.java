package com.zbank.creditrating.rules;

import java.math.BigDecimal;

/** Salary thresholds from the use case (USD). */
final class ScoringThresholds {

    static final BigDecimal HIGH_SALARY = new BigDecimal("200000");
    static final BigDecimal LOW_SALARY = new BigDecimal("50000");
    static final int MULTIPLE_CARDS = 2;

    private ScoringThresholds() {
    }
}
