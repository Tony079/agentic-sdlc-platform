package com.zbank.creditrating.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditScoreRepository extends JpaRepository<CreditScore, String> {
}
