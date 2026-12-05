package com.zbank.customer.exception;

import java.util.UUID;

/** A credit card application already exists for this identity document (HTTP 409). */
public class DuplicateApplicationException extends RuntimeException {

    public DuplicateApplicationException(UUID customerId) {
        super("A credit card application already exists for customer " + customerId);
    }
}
