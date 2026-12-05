package com.zbank.application.api.dto;

import com.zbank.application.domain.DocumentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record IdentityDocumentDetails(
        @NotNull(message = "documentType is required")
        DocumentType documentType,

        @NotBlank(message = "documentNumber is required")
        @Pattern(regexp = "^[A-Za-z0-9-]{5,20}$", message = "documentNumber must be 5-20 letters, digits or -")
        String documentNumber) {
}
