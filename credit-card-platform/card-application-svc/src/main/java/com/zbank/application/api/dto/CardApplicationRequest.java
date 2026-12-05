package com.zbank.application.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CardApplicationRequest(
        @NotNull(message = "personal is required") @Valid PersonalDetails personal,
        @NotNull(message = "employment is required") @Valid EmploymentDetails employment,
        @NotNull(message = "identityDocument is required") @Valid IdentityDocumentDetails identityDocument) {
}
