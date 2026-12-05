package com.zbank.customer.domain;

/**
 * Status of a credit card application inside the Customer Service.
 * The Customer Service only captures applications; the credit check and the card decision
 * are owned by the downstream Credit Rating and Card services.
 */
public enum ApplicationStatus {
    SUBMITTED
}
