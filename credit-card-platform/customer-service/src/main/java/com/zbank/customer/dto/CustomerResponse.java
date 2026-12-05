package com.zbank.customer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.domain.EmploymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Captured customer details; the identity document number is always masked. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerResponse(
        UUID customerId,
        String firstName,
        String lastName,
        LocalDate dateOfBirth,
        String email,
        String mobileNumber,
        AddressResponse address,
        EmploymentType employmentType,
        String employerName,
        String designation,
        BigDecimal annualSalary,
        int existingCreditCards,
        DocumentType documentType,
        String maskedDocumentNumber,
        Instant createdAt) {
}
