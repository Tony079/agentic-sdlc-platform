package com.zbank.application.domain;

/**
 * SUBMITTED -> SCORED (credit rating returned) -> APPROVED | ADDITIONAL_DOCS_REQUIRED | REJECTED (card issuance decided).
 */
public enum ApplicationStatus {
    SUBMITTED,
    SCORED,
    APPROVED,
    ADDITIONAL_DOCS_REQUIRED,
    REJECTED;

    public boolean isFinal() {
        return this == APPROVED || this == ADDITIONAL_DOCS_REQUIRED || this == REJECTED;
    }
}
