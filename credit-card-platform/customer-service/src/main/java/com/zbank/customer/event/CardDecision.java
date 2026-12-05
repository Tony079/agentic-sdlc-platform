package com.zbank.customer.event;

import com.zbank.customer.domain.ApplicationStatus;

public enum CardDecision {
    APPROVED(ApplicationStatus.APPROVED),
    REJECTED(ApplicationStatus.REJECTED),
    ADDITIONAL_DOCUMENTS_REQUIRED(ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED);

    private final ApplicationStatus applicationStatus;

    CardDecision(ApplicationStatus applicationStatus) {
        this.applicationStatus = applicationStatus;
    }

    public ApplicationStatus toApplicationStatus() {
        return applicationStatus;
    }
}
