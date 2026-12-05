package com.zbank.customer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PersonalDetailsRequest(
        @Schema(example = "John")
        @NotBlank(message = "firstName is required")
        @Size(min = 2, max = 50, message = "firstName must be between 2 and 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z .'-]*$", message = "firstName contains invalid characters")
        String firstName,

        @Schema(example = "Doe")
        @NotBlank(message = "lastName is required")
        @Size(min = 1, max = 50, message = "lastName must be between 1 and 50 characters")
        @Pattern(regexp = "^[A-Za-z][A-Za-z .'-]*$", message = "lastName contains invalid characters")
        String lastName,

        @Schema(example = "1990-05-20")
        @NotNull(message = "dateOfBirth is required")
        @Past(message = "dateOfBirth must be in the past")
        LocalDate dateOfBirth,

        @Schema(example = "john.doe@example.com")
        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 100, message = "email must be at most 100 characters")
        String email,

        @Schema(example = "+919876543210")
        @NotBlank(message = "mobileNumber is required")
        @Pattern(regexp = "^\\+?[0-9]{10,14}$", message = "mobileNumber must be 10 to 14 digits, optionally prefixed with +")
        String mobileNumber,

        @Schema(example = "221B Baker Street, London")
        @NotBlank(message = "address is required")
        @Size(min = 10, max = 250, message = "address must be between 10 and 250 characters")
        String address) {
}
