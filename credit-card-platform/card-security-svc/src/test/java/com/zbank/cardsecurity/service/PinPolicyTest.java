package com.zbank.cardsecurity.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PinPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"0000", "9999", "1234", "3456", "4321", "7654"})
    void rejectsTrivialPins(String pin) {
        assertThat(PinPolicy.violation(pin, "8273")).isPresent();
    }

    @Test
    void rejectsReuseOfFirstTimePin() {
        assertThat(PinPolicy.violation("8273", "8273")).get().asString().contains("differ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1357", "2580", "1235", "9182"})
    void acceptsReasonablePins(String pin) {
        assertThat(PinPolicy.violation(pin, "8273")).isEmpty();
    }
}
