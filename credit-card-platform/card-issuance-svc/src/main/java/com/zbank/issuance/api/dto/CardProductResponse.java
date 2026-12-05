package com.zbank.issuance.api.dto;

import com.zbank.issuance.domain.CardProduct;
import com.zbank.issuance.domain.Decision;

import java.math.BigDecimal;

public record CardProductResponse(int minScore, String cardType, BigDecimal creditLimit, Decision decision) {

    public static CardProductResponse from(CardProduct product) {
        return new CardProductResponse(product.getMinScore(), product.getCardType(), product.getCreditLimit(),
                product.getDecision());
    }
}
