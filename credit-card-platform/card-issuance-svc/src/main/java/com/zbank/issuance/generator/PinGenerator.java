package com.zbank.issuance.generator;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Random 4-digit first-time PIN that is never trivial (1111, 1234, 4321...). */
@Component
public class PinGenerator {

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        return Stream.generate(() -> String.format("%04d", random.nextInt(10_000)))
                .filter(pin -> !isTrivial(pin))
                .findFirst()
                .orElseThrow();
    }

    public static boolean isTrivial(String pin) {
        boolean allSame = pin.chars().distinct().count() == 1;
        boolean ascending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i) - pin.charAt(i - 1) == 1);
        boolean descending = IntStream.range(1, pin.length()).allMatch(i -> pin.charAt(i - 1) - pin.charAt(i) == 1);
        return allSame || ascending || descending;
    }
}
