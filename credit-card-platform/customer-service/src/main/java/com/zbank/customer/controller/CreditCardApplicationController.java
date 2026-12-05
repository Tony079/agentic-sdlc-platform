package com.zbank.customer.controller;

import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.service.CustomerApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
@Tag(name = "Credit card applications")
public class CreditCardApplicationController {

    private final CustomerApplicationService applicationService;

    public CreditCardApplicationController(CustomerApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @Operation(summary = "Apply for a new credit card")
    @ApiResponse(responseCode = "201", description = "Application submitted, credit check triggered")
    @ApiResponse(responseCode = "400", description = "Mandatory or format validation failed")
    @ApiResponse(responseCode = "409", description = "An active application already exists")
    @ApiResponse(responseCode = "422", description = "Business validation failed")
    public ResponseEntity<ApplicationResponse> apply(@Valid @RequestBody CreditCardApplicationRequest request) {
        ApplicationResponse response = applicationService.submitApplication(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.applicationId()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{applicationId}")
    @Operation(summary = "Track an application: status, credit score and allocated card")
    public ApplicationResponse getApplication(@PathVariable UUID applicationId) {
        return applicationService.getApplication(applicationId);
    }
}
