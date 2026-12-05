package com.zbank.customer.domain;

public enum CreditScoreSource {
    /** Score already available (e.g. from a credit bureau) and returned as such. */
    BUREAU,
    /** Score calculated from annual salary and number of cards held. */
    CALCULATED
}
