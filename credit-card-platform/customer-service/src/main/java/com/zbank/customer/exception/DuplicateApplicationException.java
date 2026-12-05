package com.zbank.customer.exception;

import java.util.UUID;

/** The customer already has an application in progress or approved (HTTP 409). */
public class DuplicateApplicationException extends RuntimeException {

    public DuplicateApplicationException(UUID customerId) {
        super("An active credit card application already exists for customer " + customerId);
    }
}
