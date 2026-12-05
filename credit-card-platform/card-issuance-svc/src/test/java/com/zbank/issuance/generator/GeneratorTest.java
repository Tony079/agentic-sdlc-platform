package com.zbank.issuance.generator;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneratorTest {

    private final CardNumberGenerator cardNumbers = new CardNumberGenerator();
    private final PinGenerator pins = new PinGenerator();

    @Test
    void luhnAcceptsKnownValidNumbers() {
        assertThat(Luhn.isValid("4111111111111111")).isTrue();
        assertThat(Luhn.isValid("5555555555554444")).isTrue();
        assertThat(Luhn.isValid("4111111111111112")).isFalse();
        assertThat(Luhn.checkDigit("411111111111111")).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"PLATINUM, 552741", "GOLD, 542418", "VISA, 453201"})
    void generatesValidSixteenDigitNumbersWithTypePrefix(String type, String prefix) {
        IntStream.range(0, 200).mapToObj(i -> cardNumbers.generate(type)).forEach(number -> {
            assertThat(number).hasSize(16).startsWith(prefix);
            assertThat(Luhn.isValid(number)).as(number).isTrue();
        });
    }

    @Test
    void rejectsUnknownCardType() {
        assertThatThrownBy(() -> cardNumbers.generate("BLACK")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void masksAllButLastFour() {
        assertThat(CardNumberGenerator.mask("4532011234567890")).isEqualTo("XXXX-XXXX-XXXX-7890");
    }

    @RepeatedTest(5)
    void pinIsFourDigitsAndNeverTrivial() {
        IntStream.range(0, 500).mapToObj(i -> pins.generate()).forEach(pin -> {
            assertThat(pin).matches("\\d{4}");
            assertThat(PinGenerator.isTrivial(pin)).isFalse();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0000", "1111", "1234", "6789", "4321", "9876"})
    void detectsTrivialPins(String pin) {
        assertThat(PinGenerator.isTrivial(pin)).isTrue();
    }
}
