package com.zbank.customer.exception;

import com.zbank.customer.domain.ApplicationStatus;

import java.util.UUID;

public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(UUID applicationId, ApplicationStatus from, ApplicationStatus to) {
        super("Application " + applicationId + " cannot move from " + from + " to " + to);
    }
}
