package com.zbank.creditrating.api;

import com.zbank.creditrating.api.dto.EvaluationResponse;
import com.zbank.creditrating.common.web.BusinessException;
import com.zbank.creditrating.domain.ScoreSource;
import com.zbank.creditrating.service.CreditScoreService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CreditScoreController.class)
class CreditScoreControllerTest {

    private static final String REF = "f".repeat(64);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CreditScoreService service;

    @Test
    void evaluateReturnsScore() throws Exception {
        given(service.evaluate(any())).willReturn(
                new EvaluationResponse(REF, 300, ScoreSource.CALCULATED, "CARDS_GTE_2", Instant.now()));

        mvc.perform(post("/api/v1/credit-scores/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "test-corr-1")
                        .content("""
                                {"applicationId":"0b6f2a0c-3d42-4f43-9d6b-2f4ad7b1a001",
                                 "customerId":"0b6f2a0c-3d42-4f43-9d6b-2f4ad7b1a002",
                                 "customerRef":"%s","annualSalary":90000,"existingCardsCount":2}
                                """.formatted(REF)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "test-corr-1"))
                .andExpect(jsonPath("$.score").value(300))
                .andExpect(jsonPath("$.ruleApplied").value("CARDS_GTE_2"));
    }

    @Test
    void evaluateRejectsInvalidBody() throws Exception {
        mvc.perform(post("/api/v1/credit-scores/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerRef":"not-a-hash","annualSalary":-5,"existingCardsCount":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(5));
    }

    @Test
    void getRejectsMalformedReference() throws Exception {
        mvc.perform(get("/api/v1/credit-scores/xyz"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    void getReturns404WhenNoScore() throws Exception {
        given(service.find(anyString())).willThrow(
                new BusinessException(HttpStatus.NOT_FOUND, "CREDIT_SCORE_NOT_FOUND", "none"));

        mvc.perform(get("/api/v1/credit-scores/" + REF))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CREDIT_SCORE_NOT_FOUND"));
    }
}
