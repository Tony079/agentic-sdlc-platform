package com.zbank.issuance.api;

import com.zbank.issuance.api.dto.CardProductResponse;
import com.zbank.issuance.api.dto.CardResponse;
import com.zbank.issuance.service.CardQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Cards", description = "Issued cards and allocation rules (internal)")
public class CardController {

    private final CardQueryService queryService;

    public CardController(CardQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/cards/{cardId}")
    @Operation(summary = "Card by id (masked)")
    public CardResponse byId(@PathVariable UUID cardId) {
        return queryService.byId(cardId);
    }

    @GetMapping("/cards/by-application/{applicationId}")
    @Operation(summary = "Card issued for an application (masked)")
    public CardResponse byApplication(@PathVariable UUID applicationId) {
        return queryService.byApplication(applicationId);
    }

    @GetMapping("/card-products")
    @Operation(summary = "Score bands used to allocate cards")
    public List<CardProductResponse> products() {
        return queryService.products();
    }
}
