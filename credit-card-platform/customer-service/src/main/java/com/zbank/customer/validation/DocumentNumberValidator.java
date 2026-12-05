package com.zbank.customer.validation;

import com.zbank.customer.dto.IdentityDocumentRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DocumentNumberValidator implements ConstraintValidator<ValidDocumentNumber, IdentityDocumentRequest> {

    @Override
    public boolean isValid(IdentityDocumentRequest request, ConstraintValidatorContext context) {
        // Null / blank fields are reported by @NotNull / @NotBlank on the fields themselves.
        if (request == null || request.documentType() == null
                || request.documentNumber() == null || request.documentNumber().isBlank()) {
            return true;
        }
        boolean valid = request.documentType().isValid(request.documentNumber().trim().toUpperCase());
        if (!valid) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                            "documentNumber is invalid for " + request.documentType() + ": expected "
                                    + request.documentType().getFormatDescription())
                    .addPropertyNode("documentNumber")
                    .addConstraintViolation();
        }
        return valid;
    }
}
