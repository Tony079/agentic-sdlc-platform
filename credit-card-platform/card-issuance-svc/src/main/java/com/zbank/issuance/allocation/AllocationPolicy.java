package com.zbank.issuance.allocation;

import com.zbank.issuance.domain.CardProduct;
import com.zbank.issuance.domain.Decision;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Maps a credit score to a card using score bands (agreed design):
 * >= 500 PLATINUM 40,000; >= 300 GOLD 20,000; >= 150 VISA 10,000; >= 0 additional documents required.
 * A score below every band (negative) is rejected.
 */
@Component
public class AllocationPolicy {

    public Allocation allocate(int score, List<CardProduct> products) {
        return products.stream()
                .sorted(Comparator.comparingInt(CardProduct::getMinScore).reversed())
                .filter(product -> score >= product.getMinScore())
                .findFirst()
                .map(product -> new Allocation(product.getDecision(), product.getCardType(),
                        product.getCreditLimit(), reasonFor(product.getDecision(), score)))
                .orElseGet(() -> new Allocation(Decision.REJECTED, null, null,
                        "No card product for credit score " + score));
    }

    private static String reasonFor(Decision decision, int score) {
        return decision == Decision.ADDITIONAL_DOCS_REQUIRED
                ? "Credit score " + score + " is below 150: additional documents required"
                : null;
    }
}
