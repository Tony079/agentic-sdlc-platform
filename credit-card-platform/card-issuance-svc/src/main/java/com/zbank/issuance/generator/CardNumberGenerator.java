package com.zbank.issuance.generator;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 16-digit card numbers: 6-digit issuer prefix per card type + 9 random digits + Luhn check digit. */
@Component
public class CardNumberGenerator {

    private static final Map<String, String> PREFIX_BY_TYPE = Map.of(
            "PLATINUM", "552741",
            "GOLD", "542418",
            "VISA", "453201");
    private static final int RANDOM_DIGITS = 9;

    private final SecureRandom random = new SecureRandom();

    public String generate(String cardType) {
        String prefix = PREFIX_BY_TYPE.get(cardType);
        if (prefix == null) {
            throw new IllegalArgumentException("Unknown card type " + cardType);
        }
        String body = prefix + IntStream.range(0, RANDOM_DIGITS)
                .mapToObj(i -> String.valueOf(random.nextInt(10)))
                .collect(Collectors.joining());
        return body + Luhn.checkDigit(body);
    }

    public static String mask(String cardNumber) {
        return "XXXX-XXXX-XXXX-" + cardNumber.substring(cardNumber.length() - 4);
    }
}
