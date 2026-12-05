package com.zbank.customer.dto;

import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.validation.ValidDocumentNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@ValidDocumentNumber
public record IdentityDocumentRequest(
        @Schema(example = "PASSPORT")
        @NotNull(message = "documentType is required")
        DocumentType documentType,

        @Schema(example = "A1234567")
        @NotBlank(message = "documentNumber is required")
        String documentNumber) {
}
