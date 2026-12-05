package com.zbank.creditrating.service;

import com.zbank.creditrating.api.dto.EvaluateScoreRequest;
import com.zbank.creditrating.api.dto.EvaluationResponse;
import com.zbank.creditrating.api.dto.UpsertScoreRequest;
import com.zbank.creditrating.common.web.BusinessException;
import com.zbank.creditrating.domain.CreditScoreHistoryRepository;
import com.zbank.creditrating.domain.CreditScoreRepository;
import com.zbank.creditrating.domain.ScoreSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class CreditScoreServiceIntegrationTest {

    @Autowired
    private CreditScoreService service;
    @Autowired
    private CreditScoreRepository scoreRepository;
    @Autowired
    private CreditScoreHistoryRepository historyRepository;

    @BeforeEach
    void clean() {
        historyRepository.deleteAll();
        scoreRepository.deleteAll();
    }

    @Test
    void calculatesAndStoresScoreWhenNoneOnFile() {
        String ref = ref('a');

        EvaluationResponse result = service.evaluate(request(ref, "250000", 0));

        assertThat(result.score()).isEqualTo(500);
        assertThat(result.source()).isEqualTo(ScoreSource.CALCULATED);
        assertThat(result.ruleApplied()).isEqualTo("SALARY_GT_200K");
        assertThat(scoreRepository.findById(ref)).get()
                .satisfies(stored -> assertThat(stored.getScore()).isEqualTo(500));
        assertThat(service.history(ref)).hasSize(1);
    }

    @Test
    void returnsScoreOnFileAsIs() {
        String ref = ref('b');
        service.upsertExisting(ref, new UpsertScoreRequest(720, null));

        EvaluationResponse result = service.evaluate(request(ref, "10000", 4));

        assertThat(result.score()).isEqualTo(720);
        assertThat(result.source()).isEqualTo(ScoreSource.EXISTING);
        assertThat(result.ruleApplied()).isEqualTo(CreditScoreService.EXISTING_SCORE_RULE);
        assertThat(service.find(ref).score()).isEqualTo(720);
    }

    @Test
    void secondEvaluationReusesStoredScore() {
        String ref = ref('c');
        service.evaluate(request(ref, "60000", 0));

        EvaluationResponse second = service.evaluate(request(ref, "900000", 0));

        assertThat(second.score()).isEqualTo(150);
        assertThat(second.ruleApplied()).isEqualTo(CreditScoreService.EXISTING_SCORE_RULE);
        assertThat(service.history(ref)).hasSize(2);
    }

    @Test
    void findThrowsNotFoundForUnknownCustomer() {
        assertThatThrownBy(() -> service.find(ref('d')))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("No credit score");
    }

    private static EvaluateScoreRequest request(String ref, String salary, int cards) {
        return new EvaluateScoreRequest(UUID.randomUUID(), UUID.randomUUID(), ref, new BigDecimal(salary), cards);
    }

    private static String ref(char c) {
        return String.valueOf(c).repeat(64);
    }
}
