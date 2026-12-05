package com.zbank.customer.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * New credit card application: basic user information, employment information and identity document.
 */
public record CreateCustomerRequest(
        @NotNull @Valid PersonalDetails personalDetails,
        @NotNull @Valid EmploymentDetails employmentDetails,
        @NotNull @Valid IdentityDocument identityDocument
) {
}
