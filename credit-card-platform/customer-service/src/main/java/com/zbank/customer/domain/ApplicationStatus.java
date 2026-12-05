package com.zbank.customer.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a credit card application, with the allowed transitions encoded in the enum
 * so an out-of-order or duplicate Kafka event can never move an application backwards.
 *
 * <pre>
 * SUBMITTED -> CREDIT_CHECKED -> APPROVED | REJECTED | ADDITIONAL_DOCUMENTS_REQUIRED
 * </pre>
 */
public enum ApplicationStatus {
    SUBMITTED,
    CREDIT_CHECKED,
    APPROVED,
    REJECTED,
    ADDITIONAL_DOCUMENTS_REQUIRED;

    private static final Set<ApplicationStatus> ACTIVE =
            EnumSet.of(SUBMITTED, CREDIT_CHECKED, APPROVED, ADDITIONAL_DOCUMENTS_REQUIRED);

    public boolean canTransitionTo(ApplicationStatus target) {
        return switch (this) {
            case SUBMITTED -> target == CREDIT_CHECKED || target == REJECTED;
            case CREDIT_CHECKED -> target == APPROVED || target == REJECTED || target == ADDITIONAL_DOCUMENTS_REQUIRED;
            case APPROVED, REJECTED, ADDITIONAL_DOCUMENTS_REQUIRED -> false;
        };
    }

    /** An active application blocks a new application for the same identity document. */
    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    public static Set<ApplicationStatus> activeStatuses() {
        return EnumSet.copyOf(ACTIVE);
    }
}
