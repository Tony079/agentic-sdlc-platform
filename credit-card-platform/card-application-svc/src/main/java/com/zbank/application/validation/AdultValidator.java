package com.zbank.application.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;

public class AdultValidator implements ConstraintValidator<Adult, LocalDate> {

    private static final int MAX_AGE = 120;
    private final Clock clock;
    private int minAge;

    public AdultValidator() {
        this(Clock.systemDefaultZone());
    }

    AdultValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void initialize(Adult annotation) {
        this.minAge = annotation.min();
    }

    @Override
    public boolean isValid(LocalDate dateOfBirth, ConstraintValidatorContext context) {
        if (dateOfBirth == null) {
            return true; // @NotNull reports missing values
        }
        int age = Period.between(dateOfBirth, LocalDate.now(clock)).getYears();
        return age >= minAge && age <= MAX_AGE;
    }
}
