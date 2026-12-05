package com.zbank.application.client;

public record CreditScoreResult(String customerRef, int score, String source, String ruleApplied) {
}
