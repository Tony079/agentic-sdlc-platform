package com.zbank.creditrating.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CreditScoreHistoryRepository extends JpaRepository<CreditScoreHistory, Long> {

    List<CreditScoreHistory> findByCustomerRefOrderByEvaluatedAtDesc(String customerRef);
}
