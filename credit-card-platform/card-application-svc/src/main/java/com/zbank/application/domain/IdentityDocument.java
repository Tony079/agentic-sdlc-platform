package com.zbank.application.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** Document number is stored encrypted (AES-GCM) plus a peppered hash for duplicate checks and lookups. */
@Entity
@Table(name = "identity_document")
public class IdentityDocument {

    @Id
    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 20)
    private DocumentType documentType;

    @Column(name = "document_number_enc", nullable = false, length = 256)
    private String documentNumberEnc;

    @Column(name = "document_number_hash", nullable = false, length = 64)
    private String documentNumberHash;

    protected IdentityDocument() {
    }

    public IdentityDocument(UUID customerId, DocumentType documentType, String documentNumberEnc,
                            String documentNumberHash) {
        this.documentId = UUID.randomUUID();
        this.customerId = customerId;
        this.documentType = documentType;
        this.documentNumberEnc = documentNumberEnc;
        this.documentNumberHash = documentNumberHash;
    }

    public String getDocumentNumberHash() {
        return documentNumberHash;
    }
}
