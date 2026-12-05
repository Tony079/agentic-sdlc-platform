package com.zbank.customer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.TestData;
import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.dto.AddressResponse;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.DuplicateApplicationException;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.service.CustomerApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private CustomerApplicationService applicationService;

    @Test
    void validApplicationReturns201() throws Exception {
        UUID applicationId = UUID.randomUUID();
        when(applicationService.submitApplication(any())).thenReturn(new ApplicationResponse(applicationId,
                UUID.randomUUID(), ApplicationStatus.SUBMITTED, Instant.now()));

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationId").value(applicationId.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void missingMandatoryFieldsReturn400WithFieldErrors() throws Exception {
        String body = """
                {"personalDetails": {"firstName": "", "lastName": "Doe", "email": "not-an-email",
                  "mobileNumber": "12",
                  "address": {"addressLine1": "", "city": "London1", "state": "GL", "postalCode": "!", "country": "UK"}},
                 "employmentDetails": {"employmentType": "SALARIED", "annualSalary": -1, "existingCreditCards": 0},
                 "identityDocument": {"documentType": "PASSPORT", "documentNumber": "123"}}
                """;

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.firstName")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.email")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.dateOfBirth")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.mobileNumber")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.address.addressLine1")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.address.city")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("personalDetails.address.postalCode")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("employmentDetails.annualSalary")))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem("identityDocument.documentNumber")));

        verify(applicationService, never()).submitApplication(any());
    }

    @Test
    void missingAddressIsRejected() throws Exception {
        PersonalDetailsRequest p = TestData.personal();
        var request = TestData.requestWith(new PersonalDetailsRequest(p.firstName(), p.lastName(),
                p.dateOfBirth(), p.email(), p.mobileNumber(), null),
                TestData.employment(), TestData.passport("A1234567"));

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("personalDetails.address"))
                .andExpect(jsonPath("$.errors[0].message").value("address is required"));
    }

    @Test
    void futureDateOfBirthIsRejected() throws Exception {
        PersonalDetailsRequest p = TestData.personal();
        var request = TestData.requestWith(new PersonalDetailsRequest(p.firstName(), p.lastName(),
                LocalDate.now().plusDays(1), p.email(), p.mobileNumber(), p.address()),
                TestData.employment(), TestData.passport("A1234567"));

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("personalDetails.dateOfBirth"));
    }

    @Test
    void unknownEnumValueReturns400() throws Exception {
        String body = objectMapper.writeValueAsString(TestData.validRequest()).replace("PASSPORT", "LIBRARY_CARD");

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void businessRuleViolationReturns422() throws Exception {
        when(applicationService.submitApplication(any()))
                .thenThrow(new BusinessValidationException("APPLICANT_UNDERAGE", "Applicant must be at least 18 years old"));

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("APPLICANT_UNDERAGE"));
    }

    @Test
    void duplicateApplicationReturns409() throws Exception {
        when(applicationService.submitApplication(any())).thenThrow(new DuplicateApplicationException(UUID.randomUUID()));

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_APPLICATION"));
    }

    @Test
    void customerDetailsReturned() throws Exception {
        UUID customerId = UUID.randomUUID();
        when(applicationService.getCustomer(customerId)).thenReturn(new CustomerResponse(customerId, "John", "Doe",
                LocalDate.of(1990, 5, 20), "john.doe@example.com", "+919876543210",
                new AddressResponse("221B Baker Street", null, "London", "Greater London", "NW1 6XE", "United Kingdom"),
                EmploymentType.SALARIED, "HCL Technologies", "Engineer", new BigDecimal("250000"), 1,
                DocumentType.PASSPORT, "****4567", Instant.now()));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.address.city").value("London"))
                .andExpect(jsonPath("$.address.addressLine2").doesNotExist())
                .andExpect(jsonPath("$.maskedDocumentNumber").value("****4567"));
    }

    @Test
    void unknownCustomerReturns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(applicationService.getCustomer(id)).thenThrow(new ResourceNotFoundException("Customer", id));

        mockMvc.perform(get("/api/v1/customers/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unknownApplicationReturns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(applicationService.getApplication(id)).thenThrow(new ResourceNotFoundException("Application", id));

        mockMvc.perform(get("/api/v1/customers/applications/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void invalidUuidReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/customers/applications/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }
}
