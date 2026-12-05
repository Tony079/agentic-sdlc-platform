package com.zbank.customer.exception;

/** A request that is well-formed but violates a business rule (HTTP 422). */
public class BusinessValidationException extends RuntimeException {

    private final String code;

    public BusinessValidationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
