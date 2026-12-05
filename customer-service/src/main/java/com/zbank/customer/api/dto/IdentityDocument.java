package com.zbank.customer.api.dto;

import com.zbank.customer.domain.IdentityDocumentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record IdentityDocument(
        @NotNull
        IdentityDocumentType documentType,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "must be 6 to 20 letters or digits")
        String documentNumber
) {
}
