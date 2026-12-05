package com.zbank.creditrating.rules;

import java.util.function.Predicate;

import static com.zbank.creditrating.rules.ScoringThresholds.HIGH_SALARY;
import static com.zbank.creditrating.rules.ScoringThresholds.LOW_SALARY;
import static com.zbank.creditrating.rules.ScoringThresholds.MULTIPLE_CARDS;

/**
 * Score calculation rules, evaluated top to bottom; the first match wins.
 * Order follows the use case: the "2 or more cards" rule is checked before salary.
 * Boundaries (agreed): salary > 200,000 -> 500; 50,000..200,000 inclusive -> 150; below 50,000 -> 50.
 */
public enum ScoreRule {

    CARDS_GTE_2(300, input -> input.existingCardsCount() >= MULTIPLE_CARDS),
    SALARY_GT_200K(500, input -> input.annualSalary().compareTo(HIGH_SALARY) > 0),
    SALARY_50K_TO_200K(150, input -> input.annualSalary().compareTo(LOW_SALARY) >= 0),
    SALARY_LT_50K(50, input -> true);

    private final int score;
    private final Predicate<ScoringInput> condition;

    ScoreRule(int score, Predicate<ScoringInput> condition) {
        this.score = score;
        this.condition = condition;
    }

    public int score() {
        return score;
    }

    public boolean matches(ScoringInput input) {
        return condition.test(input);
    }
}
