package com.zbank.application.client;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StubCreditRatingClientTest {

    private final StubCreditRatingClient client = new StubCreditRatingClient();

    @ParameterizedTest
    @CsvSource({"300000,2,300", "250000,1,500", "200000,0,150", "50000,0,150", "49999.99,0,50"})
    void appliesSameRulesAsCreditRatingService(String salary, int cards, int expected) {
        CreditScoreResult result = client.evaluate(new CreditScoreRequest(UUID.randomUUID(), UUID.randomUUID(),
                "a".repeat(64), new BigDecimal(salary), cards));

        assertThat(result.score()).isEqualTo(expected);
    }
}
