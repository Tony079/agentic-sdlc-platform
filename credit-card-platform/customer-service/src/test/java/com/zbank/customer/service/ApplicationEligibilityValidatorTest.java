package com.zbank.customer.service;

import com.zbank.customer.TestData;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.dto.EmploymentDetailsRequest;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationEligibilityValidatorTest {

    private final ApplicationEligibilityValidator validator = new ApplicationEligibilityValidator(
            Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void acceptsValidApplicant() {
        assertThatCode(() -> validator.validate(TestData.validRequest())).doesNotThrowAnyException();
    }

    @Test
    void rejectsApplicantYoungerThan18() {
        var request = TestData.requestWith(withDob(LocalDate.of(2009, 1, 1)), TestData.employment(),
                TestData.passport("A1234567"));

        assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("code").isEqualTo("APPLICANT_UNDERAGE");
    }

    @Test
    void acceptsApplicantTurning18Today() {
        var request = TestData.requestWith(withDob(LocalDate.of(2008, 12, 1)), TestData.employment(),
                TestData.passport("A1234567"));

        assertThatCode(() -> validator.validate(request)).doesNotThrowAnyException();
    }

    @Test
    void rejectsApplicantOlderThanMaximumAge() {
        var request = TestData.requestWith(withDob(LocalDate.of(1940, 1, 1)), TestData.employment(),
                TestData.passport("A1234567"));

        assertThatThrownBy(() -> validator.validate(request))
                .extracting("code").isEqualTo("APPLICANT_OVERAGE");
    }

    @Test
    void requiresEmployerForSalariedApplicant() {
        var employment = new EmploymentDetailsRequest(EmploymentType.SALARIED, "  ", null,
                new BigDecimal("60000"), 0);
        var request = TestData.requestWith(TestData.personal(), employment, TestData.passport("A1234567"));

        assertThatThrownBy(() -> validator.validate(request))
                .extracting("code").isEqualTo("EMPLOYER_REQUIRED");
    }

    @Test
    void doesNotRequireEmployerForStudent() {
        var employment = new EmploymentDetailsRequest(EmploymentType.STUDENT, null, null, BigDecimal.ZERO, 0);
        var request = TestData.requestWith(TestData.personal(), employment, TestData.passport("A1234567"));

        assertThatCode(() -> validator.validate(request)).doesNotThrowAnyException();
    }

    private static PersonalDetailsRequest withDob(LocalDate dob) {
        PersonalDetailsRequest p = TestData.personal();
        return new PersonalDetailsRequest(p.firstName(), p.lastName(), dob, p.email(), p.mobileNumber(), p.address());
    }
}
