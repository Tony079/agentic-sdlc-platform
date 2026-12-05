package com.zbank.creditrating.api;

import com.zbank.creditrating.api.dto.CreditScoreResponse;
import com.zbank.creditrating.api.dto.EvaluateScoreRequest;
import com.zbank.creditrating.api.dto.EvaluationResponse;
import com.zbank.creditrating.api.dto.ScoreHistoryResponse;
import com.zbank.creditrating.api.dto.UpsertScoreRequest;
import com.zbank.creditrating.service.CreditScoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/credit-scores")
@Tag(name = "Credit scores", description = "Customer credit rating")
public class CreditScoreController {

    private static final String HASH = "^[a-f0-9]{64}$";
    private static final String HASH_MESSAGE = "customerRef must be a 64-character lowercase hex hash";

    private final CreditScoreService service;

    public CreditScoreController(CreditScoreService service) {
        this.service = service;
    }

    @PostMapping("/evaluate")
    @Operation(summary = "Return the customer's score, calculating and saving it if none is on file")
    public EvaluationResponse evaluate(@Valid @RequestBody EvaluateScoreRequest request) {
        return service.evaluate(request);
    }

    @GetMapping("/{customerRef}")
    @Operation(summary = "Current score on file")
    public CreditScoreResponse get(@PathVariable @Pattern(regexp = HASH, message = HASH_MESSAGE) String customerRef) {
        return service.find(customerRef);
    }

    @GetMapping("/{customerRef}/history")
    @Operation(summary = "Every evaluation for the customer, newest first")
    public List<ScoreHistoryResponse> history(
            @PathVariable @Pattern(regexp = HASH, message = HASH_MESSAGE) String customerRef) {
        return service.history(customerRef);
    }

    @PutMapping("/{customerRef}")
    @Operation(summary = "Record a known (bureau) score for the customer")
    public CreditScoreResponse upsert(@PathVariable @Pattern(regexp = HASH, message = HASH_MESSAGE) String customerRef,
                                      @Valid @RequestBody UpsertScoreRequest request) {
        return service.upsertExisting(customerRef, request);
    }
}
