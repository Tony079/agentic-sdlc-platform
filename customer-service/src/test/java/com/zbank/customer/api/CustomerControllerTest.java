package com.zbank.customer.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.customer.TestData;
import com.zbank.customer.api.dto.CustomerResponse;
import com.zbank.customer.domain.CustomerStatus;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.domain.IdentityDocumentType;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.CustomerNotFoundException;
import com.zbank.customer.exception.DuplicateCustomerException;
import com.zbank.customer.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    private static final UUID ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private CustomerService customerService;

    private static CustomerResponse response() {
        return new CustomerResponse(ID, "Jane Doe", "jane.doe@example.com", EmploymentType.SALARIED,
                IdentityDocumentType.PASSPORT, "*****4567", CustomerStatus.APPLICATION_SUBMITTED,
                Instant.parse("2026-12-05T10:00:00Z"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(customerService.createCustomer(any())).thenReturn(response());

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/customers/" + ID))
                .andExpect(jsonPath("$.customerId").value(ID.toString()))
                .andExpect(jsonPath("$.maskedDocumentNumber").value("*****4567"))
                .andExpect(jsonPath("$.status").value("APPLICATION_SUBMITTED"));
    }

    @Test
    void invalidFieldsReturn400WithFieldErrors() throws Exception {
        Map<String, Object> body = Map.of(
                "personalDetails", Map.of(
                        "firstName", "J4ne",
                        "lastName", "",
                        "dateOfBirth", "2999-01-01",
                        "email", "not-an-email",
                        "phone", "12",
                        "address", "x"),
                "employmentDetails", Map.of(
                        "employmentType", "SALARIED",
                        "annualSalary", -1,
                        "existingCardsCount", 1),
                "identityDocument", Map.of(
                        "documentType", "PASSPORT",
                        "documentNumber", "!!"));

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors['personalDetails.firstName']").exists())
                .andExpect(jsonPath("$.errors['personalDetails.lastName']").exists())
                .andExpect(jsonPath("$.errors['personalDetails.dateOfBirth']").exists())
                .andExpect(jsonPath("$.errors['personalDetails.email']").exists())
                .andExpect(jsonPath("$.errors['personalDetails.phone']").exists())
                .andExpect(jsonPath("$.errors['employmentDetails.annualSalary']").exists())
                .andExpect(jsonPath("$.errors['identityDocument.documentNumber']").exists());
        verifyNoInteractions(customerService);
    }

    @Test
    void missingSectionsReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.personalDetails").exists())
                .andExpect(jsonPath("$.errors.employmentDetails").exists())
                .andExpect(jsonPath("$.errors.identityDocument").exists());
    }

    @Test
    void unknownEnumReturns400() throws Exception {
        String json = objectMapper.writeValueAsString(TestData.validRequest())
                .replace("\"PASSPORT\"", "\"LIBRARY_CARD\"");

        mockMvc.perform(post("/api/v1/customers").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
    }

    @Test
    void duplicateReturns409() throws Exception {
        when(customerService.createCustomer(any()))
                .thenThrow(new DuplicateCustomerException("A customer with this email already exists"));

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A customer with this email already exists"));
    }

    @Test
    void businessRuleViolationReturns422() throws Exception {
        when(customerService.createCustomer(any()))
                .thenThrow(new BusinessValidationException(List.of("Applicant must be at least 18 years old")));

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.validRequest())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.violations[0]").value("Applicant must be at least 18 years old"));
    }

    @Test
    void getReturns404WhenMissing() throws Exception {
        when(customerService.getCustomer(ID)).thenThrow(new CustomerNotFoundException(ID));

        mockMvc.perform(get("/api/v1/customers/{id}", ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void getWithInvalidIdReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/customers/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }
}
