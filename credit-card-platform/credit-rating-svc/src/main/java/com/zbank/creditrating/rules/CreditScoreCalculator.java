package com.zbank.creditrating.rules;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Function;

/** Pure function: customer facts -> the first matching {@link ScoreRule}. */
@Component
public class CreditScoreCalculator implements Function<ScoringInput, ScoreRule> {

    @Override
    public ScoreRule apply(ScoringInput input) {
        Objects.requireNonNull(input, "input");
        if (input.annualSalary() == null || input.annualSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("annualSalary must be zero or positive");
        }
        if (input.existingCardsCount() < 0) {
            throw new IllegalArgumentException("existingCardsCount must be zero or positive");
        }
        return Arrays.stream(ScoreRule.values())
                .filter(rule -> rule.matches(input))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No scoring rule matched"));
    }
}
