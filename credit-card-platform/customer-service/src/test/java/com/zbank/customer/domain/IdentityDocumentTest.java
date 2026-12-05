package com.zbank.customer.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityDocumentTest {

    @Test
    void masksAllButLastFourCharacters() {
        assertThat(new IdentityDocument(DocumentType.PASSPORT, "A1234567").getMaskedNumber()).isEqualTo("****4567");
    }

    @ParameterizedTest(name = "{0} {1} valid={2}")
    @CsvSource({
            "PASSPORT, A1234567, true",
            "PASSPORT, 12345678, false",
            "DRIVING_LICENSE, KA0120201234567, true",
            "DRIVING_LICENSE, KA01, false",
            "NATIONAL_ID, 123456789012, true",
            "NATIONAL_ID, 12345, false",
            "PAN, ABCDE1234F, true",
            "PAN, ABCDE12345, false"
    })
    void validatesDocumentFormat(DocumentType type, String number, boolean valid) {
        assertThat(type.isValid(number)).isEqualTo(valid);
    }
}
