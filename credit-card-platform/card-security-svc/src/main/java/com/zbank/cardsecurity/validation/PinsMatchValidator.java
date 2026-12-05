package com.zbank.cardsecurity.validation;

import com.zbank.cardsecurity.api.dto.PinChangeRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Objects;

public class PinsMatchValidator implements ConstraintValidator<PinsMatch, PinChangeRequest> {

    @Override
    public boolean isValid(PinChangeRequest request, ConstraintValidatorContext context) {
        if (request == null || request.newPin() == null || request.confirmNewPin() == null) {
            return true; // @NotBlank reports missing values
        }
        if (Objects.equals(request.newPin(), request.confirmNewPin())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("confirmNewPin")
                .addConstraintViolation();
        return false;
    }
}
