package com.zbank.application.validation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class AdultValidatorTest {

    private final AdultValidator validator =
            new AdultValidator(Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void init() {
        validator.initialize(TestAdult.class.getRecordComponents()[0].getAnnotation(Adult.class));
    }

    @Test
    void acceptsExactly18() {
        assertThat(validator.isValid(LocalDate.of(2008, 6, 15), null)).isTrue();
    }

    @Test
    void rejectsOneDayShortOf18() {
        assertThat(validator.isValid(LocalDate.of(2008, 6, 16), null)).isFalse();
    }

    @Test
    void rejectsImplausibleAge() {
        assertThat(validator.isValid(LocalDate.of(1900, 1, 1), null)).isFalse();
    }

    @Test
    void leavesNullToNotNull() {
        assertThat(validator.isValid(null, null)).isTrue();
    }

    private record TestAdult(@Adult LocalDate dob) {
    }
}
