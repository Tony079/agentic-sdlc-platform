package com.zbank.issuance.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CardProductRepository extends JpaRepository<CardProduct, Integer> {

    List<CardProduct> findAllByOrderByMinScoreDesc();
}
