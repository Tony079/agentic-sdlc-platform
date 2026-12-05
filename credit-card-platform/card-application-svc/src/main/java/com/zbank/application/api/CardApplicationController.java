package com.zbank.application.api;

import com.zbank.application.api.dto.ApplicationResponse;
import com.zbank.application.api.dto.CardApplicationRequest;
import com.zbank.application.service.CardApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
@Tag(name = "Card applications", description = "Apply for a new credit card")
public class CardApplicationController {

    private final CardApplicationService service;

    public CardApplicationController(CardApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Submit a credit card application; the credit score is checked immediately")
    public ResponseEntity<ApplicationResponse> apply(@Valid @RequestBody CardApplicationRequest request) {
        ApplicationResponse response = service.apply(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}").buildAndExpand(response.applicationId()).toUri())
                .body(response);
    }

    @GetMapping("/{applicationId}")
    @Operation(summary = "Application status, including the card decision once made")
    public ApplicationResponse get(@PathVariable UUID applicationId) {
        return service.get(applicationId);
    }
}
