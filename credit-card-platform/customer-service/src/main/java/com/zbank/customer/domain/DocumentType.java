package com.zbank.customer.domain;

import java.util.regex.Pattern;

/**
 * Identity documents accepted by Z Bank, each with its own format rule.
 */
public enum DocumentType {
    PASSPORT("^[A-Z][0-9]{7}$", "1 uppercase letter followed by 7 digits, e.g. A1234567"),
    DRIVING_LICENSE("^[A-Z]{2}[0-9]{13}$", "2 uppercase letters followed by 13 digits, e.g. KA0120201234567"),
    NATIONAL_ID("^[0-9]{12}$", "12 digits, e.g. 123456789012"),
    PAN("^[A-Z]{5}[0-9]{4}[A-Z]$", "5 letters, 4 digits, 1 letter, e.g. ABCDE1234F");

    private final Pattern pattern;
    private final String formatDescription;

    DocumentType(String regex, String formatDescription) {
        this.pattern = Pattern.compile(regex);
        this.formatDescription = formatDescription;
    }

    public boolean isValid(String documentNumber) {
        return documentNumber != null && pattern.matcher(documentNumber).matches();
    }

    public String getFormatDescription() {
        return formatDescription;
    }
}
