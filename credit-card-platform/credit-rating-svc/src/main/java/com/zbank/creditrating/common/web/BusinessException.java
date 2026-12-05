package com.zbank.creditrating.common.web;

import org.springframework.http.HttpStatus;

/** A domain rule was broken. Carries the HTTP status and a stable, machine-readable error code. */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public BusinessException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
