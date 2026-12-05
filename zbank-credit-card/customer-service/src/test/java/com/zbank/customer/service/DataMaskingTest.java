package com.zbank.customer.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

import static org.assertj.core.api.Assertions.assertThat;

class DataMaskingTest {

    @ParameterizedTest
    @CsvSource({"AB1234567,*****4567", "12345,*2345", "1234,****", "12,****"})
    void masksAllButLastFour(String input, String expected) {
        assertThat(DataMasking.mask(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    void masksNull(String input) {
        assertThat(DataMasking.mask(input)).isEqualTo("****");
    }
}
