package com.admitflow.Application.Service;

import com.admitflow.Application.DTO.DocumentResponse;
import com.admitflow.Application.DTO.ReviewDocumentRequest;
import com.admitflow.Application.Entity.ApplicantDocument;
import com.admitflow.Application.Entity.DocumentStatus;
import com.admitflow.Application.Entity.DocumentType;
import com.admitflow.Application.Repo.DocumentRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final ApplicationService applicationService;
    private final DocumentRepo documentRepo;
    private final DocumentStorage storage;

    public DocumentService(ApplicationService applicationService, DocumentRepo documentRepo,
            DocumentStorage storage) {
        this.applicationService = applicationService;
        this.documentRepo = documentRepo;
        this.storage = storage;
    }

    @Transactional
    public DocumentResponse upload(Long applicationId, DocumentType docType, byte[] content, UserData actor)
            throws GeneralException {
        applicationService.findById(applicationId, actor); // 404 unless this is their own application

        for (ApplicantDocument latest : latestOfEachType(applicationId)) {
            if (latest.getDocType() == docType && latest.getStatus() != DocumentStatus.REJECTED) {
                throw new GeneralException("409:This document is already uploaded");
            }
        }

        String fileRef = storage.save(content);
        return DocumentResponse.from(documentRepo.save(new ApplicantDocument(applicationId, docType, fileRef)));
    }

    public List<DocumentResponse> list(Long applicationId, UserData actor) throws GeneralException {
        applicationService.findById(applicationId, actor);
        return latestOfEachType(applicationId).stream().map(DocumentResponse::from).toList();
    }

    @Transactional
    public DocumentResponse review(Long applicationId, Long docId, ReviewDocumentRequest request, UserData actor)
            throws GeneralException {
        applicationService.findById(applicationId, actor); // 404 for another institution's application

        ApplicantDocument document = documentRepo.findByDocIdAndApplicationIdForUpdate(docId, applicationId)
                .orElseThrow(() -> new GeneralException("404:Document not found"));

        if (document.getStatus() != DocumentStatus.PENDING) {
            throw new GeneralException("409:This document has already been checked");
        }

        if (request.status() == DocumentStatus.VERIFIED) {
            document.verify();
        } else if (request.status() == DocumentStatus.REJECTED) {
            if (request.reason() == null || request.reason().isBlank()) {
                throw new GeneralException("400:Type a reason for rejecting this document");
            }
            document.reject(request.reason().trim());
        } else {
            throw new GeneralException("400:Choose verified or rejected");
        }
        return DocumentResponse.from(documentRepo.save(document));
    }

    public StoredFile readFile(Long applicationId, Long docId, UserData actor) throws GeneralException {
        String fileRef = findDocument(applicationId, docId, actor).getFileRef();
        return new StoredFile(fileRef, storage.load(fileRef));
    }

    public record StoredFile(String fileRef, byte[] content) {}

    private ApplicantDocument findDocument(Long applicationId, Long docId, UserData actor) throws GeneralException {
        applicationService.findById(applicationId, actor); // 404 for another institution's application
        return documentRepo.findByDocIdAndApplicationId(docId, applicationId)
                .orElseThrow(() -> new GeneralException("404:Document not found"));
    }

    // Old rejected uploads stay in the table; only the newest of each type counts
    private Collection<ApplicantDocument> latestOfEachType(Long applicationId) {
        Map<DocumentType, ApplicantDocument> latest = new EnumMap<>(DocumentType.class);
        for (ApplicantDocument document : documentRepo.findByApplicationIdOrderByDocIdAsc(applicationId)) {
            latest.put(document.getDocType(), document);
        }
        return latest.values();
    }
}