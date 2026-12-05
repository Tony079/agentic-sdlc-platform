package com.zbank.customer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Request to apply for a new Z Bank credit card. Minimal fields as per the use case:
 * basic user information, employment information and identity document.
 */
public record CreditCardApplicationRequest(
        @NotNull(message = "personalDetails is required") @Valid PersonalDetailsRequest personalDetails,
        @NotNull(message = "employmentDetails is required") @Valid EmploymentDetailsRequest employmentDetails,
        @NotNull(message = "identityDocument is required") @Valid IdentityDocumentRequest identityDocument) {
}
