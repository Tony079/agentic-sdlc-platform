package com.zbank.customer.controller;

import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.service.CustomerApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers")
public class CustomerController {

    private final CustomerApplicationService applicationService;

    public CustomerController(CustomerApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/{customerId}")
    @Operation(summary = "Customer profile with current credit score (document number masked)")
    public CustomerResponse getCustomer(@PathVariable UUID customerId) {
        return applicationService.getCustomer(customerId);
    }

    @GetMapping("/{customerId}/applications")
    @Operation(summary = "All credit card applications of a customer, newest first")
    public List<ApplicationResponse> getApplications(@PathVariable UUID customerId) {
        return applicationService.getCustomerApplications(customerId);
    }
}
