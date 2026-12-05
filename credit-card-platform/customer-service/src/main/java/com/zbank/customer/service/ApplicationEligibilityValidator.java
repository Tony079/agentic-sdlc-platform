package com.zbank.customer.service;

import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.exception.BusinessValidationException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Business validations applied after the format validations (Bean Validation) have passed.
 * Each rule is a function that returns an error when the rule is broken; the first failing rule wins.
 */
@Component
public class ApplicationEligibilityValidator {

    static final int MINIMUM_AGE = 18;
    static final int MAXIMUM_AGE = 75;

    private final Clock clock;
    private final List<Function<CreditCardApplicationRequest, Optional<BusinessValidationException>>> rules;

    public ApplicationEligibilityValidator(Clock clock) {
        this.clock = clock;
        this.rules = List.of(
                this::applicantMustBeAdult,
                this::applicantMustBeWithinMaximumAge,
                ApplicationEligibilityValidator::employerRequiredForEmployedApplicants);
    }

    public void validate(CreditCardApplicationRequest request) {
        rules.stream()
                .map(rule -> rule.apply(request))
                .flatMap(Optional::stream)
                .findFirst()
                .ifPresent(error -> {
                    throw error;
                });
    }

    private Optional<BusinessValidationException> applicantMustBeAdult(CreditCardApplicationRequest request) {
        return age(request) < MINIMUM_AGE
                ? Optional.of(new BusinessValidationException("APPLICANT_UNDERAGE",
                "Applicant must be at least " + MINIMUM_AGE + " years old"))
                : Optional.empty();
    }

    private Optional<BusinessValidationException> applicantMustBeWithinMaximumAge(CreditCardApplicationRequest request) {
        return age(request) > MAXIMUM_AGE
                ? Optional.of(new BusinessValidationException("APPLICANT_OVERAGE",
                "Applicant must be at most " + MAXIMUM_AGE + " years old"))
                : Optional.empty();
    }

    private static Optional<BusinessValidationException> employerRequiredForEmployedApplicants(
            CreditCardApplicationRequest request) {
        var employment = request.employmentDetails();
        boolean missingEmployer = employment.employmentType().requiresEmployerName()
                && Optional.ofNullable(employment.employerName()).map(String::isBlank).orElse(true);
        return missingEmployer
                ? Optional.of(new BusinessValidationException("EMPLOYER_REQUIRED",
                "employerName is required for employment type " + employment.employmentType()))
                : Optional.empty();
    }

    private int age(CreditCardApplicationRequest request) {
        return Period.between(request.personalDetails().dateOfBirth(), LocalDate.now(clock)).getYears();
    }
}
