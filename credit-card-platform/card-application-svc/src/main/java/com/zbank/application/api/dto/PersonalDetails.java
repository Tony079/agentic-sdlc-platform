package com.zbank.application.api.dto;

import com.zbank.application.validation.Adult;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PersonalDetails(
        @NotBlank(message = "firstName is required")
        @Size(max = 50, message = "firstName must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z '-]*$", message = "firstName may contain letters, spaces, ' and - only")
        String firstName,

        @NotBlank(message = "lastName is required")
        @Size(max = 50, message = "lastName must be at most 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z '-]*$", message = "lastName may contain letters, spaces, ' and - only")
        String lastName,

        @NotNull(message = "dateOfBirth is required")
        @Adult
        LocalDate dateOfBirth,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        @Size(max = 100, message = "email must be at most 100 characters")
        String email,

        @NotBlank(message = "mobile is required")
        @Pattern(regexp = "^\\+?[0-9]{10,14}$", message = "mobile must be 10-14 digits, optionally starting with +")
        String mobile,

        @NotBlank(message = "addressLine is required")
        @Size(max = 200, message = "addressLine must be at most 200 characters")
        String addressLine,

        @NotBlank(message = "city is required")
        @Size(max = 50, message = "city must be at most 50 characters")
        String city,

        @NotBlank(message = "country is required")
        @Pattern(regexp = "^[A-Z]{2}$", message = "country must be an ISO 3166-1 alpha-2 code, e.g. US")
        String country) {
}
