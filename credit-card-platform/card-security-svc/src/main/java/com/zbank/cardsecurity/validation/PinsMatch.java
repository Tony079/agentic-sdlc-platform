package com.zbank.cardsecurity.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** newPin and confirmNewPin must be equal. Reported on the confirmNewPin field. */
@Documented
@Constraint(validatedBy = PinsMatchValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PinsMatch {

    String message() default "confirmNewPin must match newPin";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
