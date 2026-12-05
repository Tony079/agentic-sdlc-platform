package com.zbank.customer.api.dto;

import com.zbank.customer.domain.CustomerStatus;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.domain.IdentityDocumentType;

import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
        UUID customerId,
        String fullName,
        String email,
        EmploymentType employmentType,
        IdentityDocumentType documentType,
        String maskedDocumentNumber,
        CustomerStatus status,
        Instant createdAt
) {
}
