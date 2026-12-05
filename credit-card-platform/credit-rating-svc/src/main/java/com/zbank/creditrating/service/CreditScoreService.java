package com.zbank.creditrating.service;

import com.zbank.creditrating.api.dto.CreditScoreResponse;
import com.zbank.creditrating.api.dto.EvaluateScoreRequest;
import com.zbank.creditrating.api.dto.EvaluationResponse;
import com.zbank.creditrating.api.dto.ScoreHistoryResponse;
import com.zbank.creditrating.api.dto.UpsertScoreRequest;
import com.zbank.creditrating.common.web.BusinessException;
import com.zbank.creditrating.domain.CreditScore;
import com.zbank.creditrating.domain.CreditScoreHistory;
import com.zbank.creditrating.domain.CreditScoreHistoryRepository;
import com.zbank.creditrating.domain.CreditScoreRepository;
import com.zbank.creditrating.domain.ScoreSource;
import com.zbank.creditrating.rules.CreditScoreCalculator;
import com.zbank.creditrating.rules.ScoreRule;
import com.zbank.creditrating.rules.ScoringInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CreditScoreService {

    public static final String EXISTING_SCORE_RULE = "EXISTING_SCORE";
    private static final Logger log = LoggerFactory.getLogger(CreditScoreService.class);

    private final CreditScoreRepository scoreRepository;
    private final CreditScoreHistoryRepository historyRepository;
    private final CreditScoreCalculator calculator;

    public CreditScoreService(CreditScoreRepository scoreRepository,
                              CreditScoreHistoryRepository historyRepository,
                              CreditScoreCalculator calculator) {
        this.scoreRepository = scoreRepository;
        this.historyRepository = historyRepository;
        this.calculator = calculator;
    }

    /**
     * Rule 1: a score already on file is returned as is.
     * Rule 2: otherwise it is calculated from salary and cards held, and saved as the customer's score.
     */
    @Transactional
    public EvaluationResponse evaluate(EvaluateScoreRequest request) {
        EvaluationResponse result = scoreRepository.findById(request.customerRef())
                .map(existing -> {
                    existing.linkCustomer(request.customerId());
                    return new EvaluationResponse(existing.getCustomerRef(), existing.getScore(),
                            existing.getSource(), EXISTING_SCORE_RULE, existing.getUpdatedAt());
                })
                .orElseGet(() -> calculateAndStore(request));

        historyRepository.save(new CreditScoreHistory(request.customerRef(), request.applicationId(),
                result.score(), result.ruleApplied(), request.annualSalary(), request.existingCardsCount()));
        log.info("Credit score for application {} = {} ({})", request.applicationId(), result.score(),
                result.ruleApplied());
        return result;
    }

    @Transactional(readOnly = true)
    public CreditScoreResponse find(String customerRef) {
        return scoreRepository.findById(customerRef)
                .map(CreditScoreResponse::from)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CREDIT_SCORE_NOT_FOUND",
                        "No credit score on file for this customer"));
    }

    @Transactional(readOnly = true)
    public List<ScoreHistoryResponse> history(String customerRef) {
        return historyRepository.findByCustomerRefOrderByEvaluatedAtDesc(customerRef).stream()
                .map(ScoreHistoryResponse::from)
                .toList();
    }

    /** Stores a known (bureau) score. Later evaluations return it as is. */
    @Transactional
    public CreditScoreResponse upsertExisting(String customerRef, UpsertScoreRequest request) {
        CreditScore score = scoreRepository.findById(customerRef)
                .map(found -> {
                    found.update(request.score(), ScoreSource.EXISTING);
                    found.linkCustomer(request.customerId());
                    return found;
                })
                .orElseGet(() -> scoreRepository.save(
                        new CreditScore(customerRef, request.customerId(), request.score(), ScoreSource.EXISTING)));
        return CreditScoreResponse.from(score);
    }

    private EvaluationResponse calculateAndStore(EvaluateScoreRequest request) {
        ScoreRule rule = calculator.apply(new ScoringInput(request.annualSalary(), request.existingCardsCount()));
        CreditScore saved = scoreRepository.save(new CreditScore(request.customerRef(), request.customerId(),
                rule.score(), ScoreSource.CALCULATED));
        return new EvaluationResponse(saved.getCustomerRef(), saved.getScore(), saved.getSource(), rule.name(),
                saved.getUpdatedAt());
    }
}
