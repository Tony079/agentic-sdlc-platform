package com.zbank.issuance.api;

import com.zbank.issuance.api.dto.CardProductResponse;
import com.zbank.issuance.common.web.BusinessException;
import com.zbank.issuance.domain.Decision;
import com.zbank.issuance.service.CardQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardController.class)
class CardControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    CardQueryService queryService;

    @Test
    void listsProducts() throws Exception {
        given(queryService.products()).willReturn(List.of(
                new CardProductResponse(500, "PLATINUM", new BigDecimal("40000"), Decision.APPROVED)));

        mvc.perform(get("/api/v1/card-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cardType").value("PLATINUM"));
    }

    @Test
    void unknownCardIs404() throws Exception {
        UUID id = UUID.randomUUID();
        given(queryService.byId(id)).willThrow(new BusinessException(HttpStatus.NOT_FOUND, "CARD_NOT_FOUND", "x"));

        mvc.perform(get("/api/v1/cards/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CARD_NOT_FOUND"));
    }
}
