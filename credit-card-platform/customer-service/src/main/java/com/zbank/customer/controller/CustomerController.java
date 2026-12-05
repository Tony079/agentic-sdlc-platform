package com.zbank.customer.controller;

import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.service.CustomerApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Customer submission: one request creates the customer (with address, employment and
 * identity details) and the credit card application.
 */
@RestController
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers")
public class CustomerController {

    private final CustomerApplicationService applicationService;

    public CustomerController(CustomerApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit customer details: creates the customer and the credit card application")
    @ApiResponse(responseCode = "201", description = "Customer and application created, credit check triggered")
    @ApiResponse(responseCode = "400", description = "Mandatory or format validation failed")
    @ApiResponse(responseCode = "409", description = "An application already exists for this identity document")
    @ApiResponse(responseCode = "422", description = "Business validation failed")
    public ApplicationResponse submit(@Valid @RequestBody CreditCardApplicationRequest request) {
        return applicationService.submitApplication(request);
    }

    @GetMapping("/{customerId}")
    @Operation(summary = "Get customer details by customer id (identity document number masked)")
    @ApiResponse(responseCode = "200", description = "Customer found")
    @ApiResponse(responseCode = "404", description = "Customer not found")
    public CustomerResponse getCustomer(@PathVariable UUID customerId) {
        return applicationService.getCustomer(customerId);
    }

    @GetMapping("/applications/{applicationId}")
    @Operation(summary = "Get a submitted application by id")
    public ApplicationResponse getApplication(@PathVariable UUID applicationId) {
        return applicationService.getApplication(applicationId);
    }
}
