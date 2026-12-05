package com.zbank.application.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Predicate;

/**
 * In-process credit scoring for running card-application-svc on its own (clients.credit-rating.mode=stub).
 * Applies the same rules as credit-rating-svc, in the same order; nothing is stored.
 */
@Component
@ConditionalOnProperty(name = "clients.credit-rating.mode", havingValue = "stub")
public class StubCreditRatingClient implements CreditRatingClient {

    private static final Logger log = LoggerFactory.getLogger(StubCreditRatingClient.class);
    private static final BigDecimal HIGH = new BigDecimal("200000");
    private static final BigDecimal LOW = new BigDecimal("50000");

    private record Rule(String name, int score, Predicate<CreditScoreRequest> matches) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("CARDS_GTE_2", 300, r -> r.existingCardsCount() >= 2),
            new Rule("SALARY_GT_200K", 500, r -> r.annualSalary().compareTo(HIGH) > 0),
            new Rule("SALARY_50K_TO_200K", 150, r -> r.annualSalary().compareTo(LOW) >= 0),
            new Rule("SALARY_LT_50K", 50, r -> true));

    public StubCreditRatingClient() {
        log.warn("Using STUB credit rating (standalone mode) - credit-rating-svc is not called");
    }

    @Override
    public CreditScoreResult evaluate(CreditScoreRequest request) {
        Rule rule = RULES.stream().filter(r -> r.matches().test(request)).findFirst().orElseThrow();
        return new CreditScoreResult(request.customerRef(), rule.score(), "CALCULATED", rule.name());
    }
}
