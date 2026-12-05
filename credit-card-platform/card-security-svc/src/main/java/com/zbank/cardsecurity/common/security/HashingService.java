package com.zbank.cardsecurity.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Peppered SHA-256 used to look up sensitive values (card and document numbers) without storing them in clear.
 * The pepper must be the same in every service so that hashes match across service boundaries.
 */
@Component
public class HashingService {

    private final byte[] pepper;

    public HashingService(@Value("${security.hash.pepper}") String pepper) {
        if (pepper == null || pepper.length() < 16) {
            throw new IllegalStateException("security.hash.pepper must be at least 16 characters");
        }
        this.pepper = pepper.getBytes(StandardCharsets.UTF_8);
    }

    public String hashDocumentNumber(String documentNumber) {
        return sha256(documentNumber.trim().toUpperCase(Locale.ROOT));
    }

    public String hashCardNumber(String cardNumber) {
        return sha256(cardNumber.replaceAll("[\\s-]", ""));
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(pepper);
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
