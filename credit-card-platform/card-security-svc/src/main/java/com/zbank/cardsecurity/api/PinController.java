package com.zbank.cardsecurity.api;

import com.zbank.cardsecurity.api.dto.PinAuditResponse;
import com.zbank.cardsecurity.api.dto.PinChangeRequest;
import com.zbank.cardsecurity.api.dto.PinChangeResponse;
import com.zbank.cardsecurity.service.PinService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cards")
@Tag(name = "Card PIN", description = "First-time login: change the default PIN")
public class PinController {

    private final PinService pinService;

    public PinController(PinService pinService) {
        this.pinService = pinService;
    }

    @PostMapping("/pin/change")
    @Operation(summary = "Replace the first-time PIN (records the PIN_GENERATED audit entry)")
    public PinChangeResponse changePin(@Valid @RequestBody PinChangeRequest request, HttpServletRequest http) {
        return pinService.changeFirstTimePin(request, http.getRemoteAddr());
    }

    @GetMapping("/{cardId}/pin-audit")
    @Operation(summary = "PIN audit trail for a card (internal)")
    public List<PinAuditResponse> audit(@PathVariable UUID cardId) {
        return pinService.auditTrail(cardId);
    }
}
