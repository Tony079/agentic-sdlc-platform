package com.zbank.creditrating.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreditScoreCalculatorTest {

    private final CreditScoreCalculator calculator = new CreditScoreCalculator();

    @ParameterizedTest(name = "salary={0}, cards={1} -> {2} ({3})")
    @CsvSource({
            // 2+ cards is checked first and wins over salary
            "300000,    2, CARDS_GTE_2,        300",
            "10000,     5, CARDS_GTE_2,        300",
            // salary bands
            "300000,    1, SALARY_GT_200K,     500",
            "200000.01, 0, SALARY_GT_200K,     500",
            "200000,    0, SALARY_50K_TO_200K, 150",
            "120000,    1, SALARY_50K_TO_200K, 150",
            "50000,     0, SALARY_50K_TO_200K, 150",
            "49999.99,  0, SALARY_LT_50K,      50",
            "0,         0, SALARY_LT_50K,      50"
    })
    void picksFirstMatchingRule(String salary, int cards, ScoreRule expectedRule, int expectedScore) {
        ScoreRule rule = calculator.apply(new ScoringInput(new BigDecimal(salary), cards));

        assertThat(rule).isEqualTo(expectedRule);
        assertThat(rule.score()).isEqualTo(expectedScore);
    }

    @Test
    void rejectsNegativeSalary() {
        assertThatThrownBy(() -> calculator.apply(new ScoringInput(new BigDecimal("-1"), 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeCardCount() {
        assertThatThrownBy(() -> calculator.apply(new ScoringInput(BigDecimal.TEN, -1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
