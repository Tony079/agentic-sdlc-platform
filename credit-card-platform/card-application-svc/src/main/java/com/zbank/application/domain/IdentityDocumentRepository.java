package com.zbank.application.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IdentityDocumentRepository extends JpaRepository<IdentityDocument, UUID> {

    boolean existsByDocumentTypeAndDocumentNumberHash(DocumentType documentType, String documentNumberHash);
}
