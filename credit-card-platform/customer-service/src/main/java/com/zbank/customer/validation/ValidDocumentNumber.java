package com.zbank.customer.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that the identity document number matches the format of its document type.
 */
@Documented
@Constraint(validatedBy = DocumentNumberValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDocumentNumber {

    String message() default "documentNumber does not match the format of the documentType";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
