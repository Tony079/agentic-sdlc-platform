package com.zbank.customer.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PersonalDetails(
        @NotBlank @Size(max = 50)
        @Pattern(regexp = "^[\\p{L}][\\p{L} .'-]*$", message = "must contain only letters, spaces, '.', ''' or '-'")
        String firstName,

        @NotBlank @Size(max = 50)
        @Pattern(regexp = "^[\\p{L}][\\p{L} .'-]*$", message = "must contain only letters, spaces, '.', ''' or '-'")
        String lastName,

        @NotNull @Past
        LocalDate dateOfBirth,

        @NotBlank @Email @Size(max = 120)
        String email,

        @NotBlank
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "must be 10 to 15 digits, optionally starting with +")
        String phone,

        @NotBlank @Size(max = 250)
        String address
) {
}
