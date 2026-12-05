package com.zbank.application.client;

/** Synchronous call to credit-rating-svc (agreed design: scoring happens during the apply request). */
public interface CreditRatingClient {

    CreditScoreResult evaluate(CreditScoreRequest request);
}
