package com.zbank.customer.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStatusTest {

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @CsvSource({
            "SUBMITTED, CREDIT_CHECKED, true",
            "SUBMITTED, REJECTED, true",
            "SUBMITTED, APPROVED, false",
            "CREDIT_CHECKED, APPROVED, true",
            "CREDIT_CHECKED, ADDITIONAL_DOCUMENTS_REQUIRED, true",
            "CREDIT_CHECKED, REJECTED, true",
            "CREDIT_CHECKED, SUBMITTED, false",
            "APPROVED, REJECTED, false",
            "REJECTED, CREDIT_CHECKED, false"
    })
    void enforcesStateMachine(ApplicationStatus from, ApplicationStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    void rejectedApplicationIsNotActive() {
        assertThat(ApplicationStatus.REJECTED.isActive()).isFalse();
        assertThat(ApplicationStatus.activeStatuses()).doesNotContain(ApplicationStatus.REJECTED);
    }
}
