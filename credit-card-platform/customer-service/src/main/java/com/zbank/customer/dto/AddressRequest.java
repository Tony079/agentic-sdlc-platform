package com.zbank.customer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @Schema(example = "221B Baker Street")
        @NotBlank(message = "addressLine1 is required")
        @Size(min = 3, max = 100, message = "addressLine1 must be between 3 and 100 characters")
        String addressLine1,

        @Schema(example = "Marylebone")
        @Size(max = 100, message = "addressLine2 must be at most 100 characters")
        String addressLine2,

        @Schema(example = "London")
        @NotBlank(message = "city is required")
        @Size(max = 50, message = "city must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z .'-]*$", message = "city contains invalid characters")
        String city,

        @Schema(example = "Greater London")
        @NotBlank(message = "state is required")
        @Size(max = 50, message = "state must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z .'-]*$", message = "state contains invalid characters")
        String state,

        @Schema(example = "NW1 6XE")
        @NotBlank(message = "postalCode is required")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9 -]{2,9}$", message = "postalCode must be 3 to 10 letters, digits, spaces or hyphens")
        String postalCode,

        @Schema(example = "United Kingdom")
        @NotBlank(message = "country is required")
        @Size(max = 50, message = "country must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z .'-]*$", message = "country contains invalid characters")
        String country) {
}
