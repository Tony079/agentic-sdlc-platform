package com.zbank.issuance.generator;

import java.util.stream.IntStream;

/** Luhn (mod 10) check digit used by payment card numbers. */
public final class Luhn {

    private Luhn() {
    }

    public static int checkDigit(String digitsWithoutCheck) {
        int sum = sum(digitsWithoutCheck, true);
        return (10 - sum % 10) % 10;
    }

    public static boolean isValid(String number) {
        return number != null && number.matches("\\d{12,19}") && sum(number, false) % 10 == 0;
    }

    private static int sum(String digits, boolean doubleRightmost) {
        int length = digits.length();
        return IntStream.range(0, length)
                .map(i -> {
                    int digit = digits.charAt(length - 1 - i) - '0';
                    boolean doubleIt = (i % 2 == 0) == doubleRightmost;
                    int value = doubleIt ? digit * 2 : digit;
                    return value > 9 ? value - 9 : value;
                })
                .sum();
    }
}
