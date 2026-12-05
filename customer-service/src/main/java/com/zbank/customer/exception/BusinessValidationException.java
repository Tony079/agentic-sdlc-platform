package com.zbank.customer.exception;

import java.util.List;

public class BusinessValidationException extends RuntimeException {

    private final List<String> violations;

    public BusinessValidationException(List<String> violations) {
        super(String.join("; ", violations));
        this.violations = List.copyOf(violations);
    }

    public List<String> getViolations() {
        return violations;
    }
}
