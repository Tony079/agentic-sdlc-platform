package com.zbank.customer.validation;

import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.dto.IdentityDocumentRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentNumberValidatorTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void validPassportPasses() {
        assertThat(validator.validate(new IdentityDocumentRequest(DocumentType.PASSPORT, "A1234567"))).isEmpty();
    }

    @Test
    void lowerCaseIsNormalisedBeforeValidation() {
        assertThat(validator.validate(new IdentityDocumentRequest(DocumentType.PAN, "abcde1234f"))).isEmpty();
    }

    @Test
    void numberNotMatchingTypeFailsOnDocumentNumberField() {
        Set<ConstraintViolation<IdentityDocumentRequest>> violations =
                validator.validate(new IdentityDocumentRequest(DocumentType.NATIONAL_ID, "A1234567"));

        assertThat(violations).singleElement().satisfies(v -> {
            assertThat(v.getPropertyPath()).hasToString("documentNumber");
            assertThat(v.getMessage()).contains("NATIONAL_ID");
        });
    }

    @Test
    void blankNumberReportsOnlyNotBlank() {
        assertThat(validator.validate(new IdentityDocumentRequest(DocumentType.PASSPORT, " ")))
                .singleElement()
                .extracting(ConstraintViolation::getMessage).isEqualTo("documentNumber is required");
    }
}
