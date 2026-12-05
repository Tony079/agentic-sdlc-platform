package com.zbank.customer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class IdentityDocument {

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private DocumentType documentType;

    @Column(name = "document_number", nullable = false, length = 30)
    private String documentNumber;

    protected IdentityDocument() {
    }

    public IdentityDocument(DocumentType documentType, String documentNumber) {
        this.documentType = documentType;
        this.documentNumber = documentNumber;
    }

    public DocumentType getDocumentType() {
        return documentType;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    /** Only the last 4 characters are ever exposed outside the service. */
    public String getMaskedNumber() {
        int visible = Math.min(4, documentNumber.length());
        return "*".repeat(documentNumber.length() - visible)
                + documentNumber.substring(documentNumber.length() - visible);
    }
}
