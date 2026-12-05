package com.zbank.issuance.allocation;

import com.zbank.issuance.domain.CardProduct;
import com.zbank.issuance.domain.Decision;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AllocationPolicyTest {

    private static final List<CardProduct> PRODUCTS = List.of(
            new CardProduct(0, null, null, Decision.ADDITIONAL_DOCS_REQUIRED),
            new CardProduct(150, "VISA", new BigDecimal("10000"), Decision.APPROVED),
            new CardProduct(500, "PLATINUM", new BigDecimal("40000"), Decision.APPROVED),
            new CardProduct(300, "GOLD", new BigDecimal("20000"), Decision.APPROVED));

    private final AllocationPolicy policy = new AllocationPolicy();

    @ParameterizedTest(name = "score {0} -> {1} {2}")
    @CsvSource({
            "500, APPROVED, PLATINUM, 40000",
            "850, APPROVED, PLATINUM, 40000",
            "499, APPROVED, GOLD,     20000",
            "300, APPROVED, GOLD,     20000",
            "299, APPROVED, VISA,     10000",
            "150, APPROVED, VISA,     10000",
            "149, ADDITIONAL_DOCS_REQUIRED, ,",
            "50,  ADDITIONAL_DOCS_REQUIRED, ,",
            "0,   ADDITIONAL_DOCS_REQUIRED, ,",
            "-1,  REJECTED, ,"
    })
    void allocatesByScoreBand(int score, Decision decision, String cardType, BigDecimal limit) {
        Allocation allocation = policy.allocate(score, PRODUCTS);

        assertThat(allocation.decision()).isEqualTo(decision);
        assertThat(allocation.cardType()).isEqualTo(cardType);
        if (limit == null) {
            assertThat(allocation.creditLimit()).isNull();
        } else {
            assertThat(allocation.creditLimit()).isEqualByComparingTo(limit);
        }
        assertThat(allocation.reason() == null).isEqualTo(decision == Decision.APPROVED);
    }
}
