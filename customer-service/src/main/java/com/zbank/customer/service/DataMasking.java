package com.zbank.customer.service;

import java.util.Optional;

public final class DataMasking {

    private static final int VISIBLE_CHARS = 4;

    private DataMasking() {
    }

    /** Masks all but the last four characters, e.g. {@code AB1234567} becomes {@code *****4567}. */
    public static String mask(String value) {
        return Optional.ofNullable(value)
                .filter(v -> v.length() > VISIBLE_CHARS)
                .map(v -> "*".repeat(v.length() - VISIBLE_CHARS) + v.substring(v.length() - VISIBLE_CHARS))
                .orElse("****");
    }
}
