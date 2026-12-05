package com.zbank.customer.exception;


/** A credit card application already exists for this identity document (HTTP 409). */
public class DuplicateApplicationException extends RuntimeException {

    public DuplicateApplicationException(Long customerId) {
        super("A credit card application already exists for customer " + customerId);
    }
}
