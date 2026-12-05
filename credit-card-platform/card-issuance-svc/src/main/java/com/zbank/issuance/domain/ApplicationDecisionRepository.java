package com.zbank.issuance.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ApplicationDecisionRepository extends JpaRepository<ApplicationDecision, UUID> {
}
