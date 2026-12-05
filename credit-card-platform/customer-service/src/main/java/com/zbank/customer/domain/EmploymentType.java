package com.zbank.customer.domain;

public enum EmploymentType {
    SALARIED,
    SELF_EMPLOYED,
    BUSINESS_OWNER,
    RETIRED,
    STUDENT,
    UNEMPLOYED;

    /** Employer / business name is mandatory for these employment types. */
    public boolean requiresEmployerName() {
        return this == SALARIED || this == SELF_EMPLOYED || this == BUSINESS_OWNER;
    }
}
