package com.zbank.cardsecurity.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PinAuditRepository extends JpaRepository<PinAudit, Long> {

    List<PinAudit> findByCardIdOrderByAuditIdAsc(UUID cardId);
}
