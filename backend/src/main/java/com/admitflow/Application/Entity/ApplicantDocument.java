package com.admitflow.Application.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "applicant_documents")
public class ApplicantDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "doc_id")
    private Long docId;

    @Column(name = "application_id", nullable = false, updatable = false)
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 64)
    private DocumentType docType;

    @Column(name = "file_ref", nullable = false)
    private String fileRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private DocumentStatus status;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ApplicantDocument() {}

    public ApplicantDocument(Long applicationId, DocumentType docType, String fileRef) {
        this.applicationId = applicationId;
        this.docType = docType;
        this.fileRef = fileRef;
        this.status = DocumentStatus.PENDING;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getDocId() {
        return docId;
    }

    public void verify() {
        this.status = DocumentStatus.VERIFIED;
        this.rejectionReason = null;
    }

    public void reject(String reason) {
        this.status = DocumentStatus.REJECTED;
        this.rejectionReason = reason;
    }

    public String getFileRef() {
        return fileRef;
    }

    public DocumentType getDocType() {
        return docType;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }
}