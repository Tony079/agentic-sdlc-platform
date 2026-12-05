package com.zbank.issuance.service;

import com.zbank.issuance.api.dto.CardProductResponse;
import com.zbank.issuance.api.dto.CardResponse;
import com.zbank.issuance.common.web.BusinessException;
import com.zbank.issuance.domain.CardProductRepository;
import com.zbank.issuance.domain.CreditCardRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CardQueryService {

    private final CreditCardRepository cardRepository;
    private final CardProductRepository productRepository;

    public CardQueryService(CreditCardRepository cardRepository, CardProductRepository productRepository) {
        this.cardRepository = cardRepository;
        this.productRepository = productRepository;
    }

    public CardResponse byId(UUID cardId) {
        return cardRepository.findById(cardId).map(CardResponse::from)
                .orElseThrow(() -> notFound("Card " + cardId + " not found"));
    }

    public CardResponse byApplication(UUID applicationId) {
        return cardRepository.findByApplicationId(applicationId).map(CardResponse::from)
                .orElseThrow(() -> notFound("No card issued for application " + applicationId));
    }

    public List<CardProductResponse> products() {
        return productRepository.findAllByOrderByMinScoreDesc().stream().map(CardProductResponse::from).toList();
    }

    private static BusinessException notFound(String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, "CARD_NOT_FOUND", message);
    }
}
