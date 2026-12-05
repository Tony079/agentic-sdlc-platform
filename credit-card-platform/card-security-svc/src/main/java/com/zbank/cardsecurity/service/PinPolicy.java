package com.zbank.cardsecurity.service;

import java.util.Optional;
import java.util.stream.IntStream;

/** Business rules for a new PIN, checked after the caller's credentials are verified. */
public final class PinPolicy {

    private PinPolicy() {
    }

    /** Returns the broken rule, if any. */
    public static Optional<String> violation(String newPin, String firstTimePin) {
        if (newPin.equals(firstTimePin)) {
            return Optional.of("New PIN must differ from the first-time PIN");
        }
        if (isTrivial(newPin)) {
            return Optional.of("New PIN is too easy to guess (repeated or sequential digits)");
        }
        return Optional.empty();
    }

    static boolean isTrivial(String pin) {
        boolean allSame = pin.chars().distinct().count() == 1;
        boolean ascending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i) - pin.charAt(i - 1) == 1);
        boolean descending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i - 1) - pin.charAt(i) == 1);
        return allSame || ascending || descending;
    }
}
