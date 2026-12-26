package com.admitflow.Application.DTO;

import com.admitflow.Application.Entity.ApplicantDocument;

public record DocumentResponse(
        Long docId,
        String docType,
        String status,
        String rejectionReason
) {
    public static DocumentResponse from(ApplicantDocument document) {
        return new DocumentResponse(
                document.getDocId(),
                document.getDocType().name(),
                document.getStatus().name(),
                document.getRejectionReason());
    }
}