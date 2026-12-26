package com.admitflow.Application.Controller;

import com.admitflow.Application.DTO.DocumentResponse;
import com.admitflow.Application.Entity.DocumentType;
import com.admitflow.Application.Service.DocumentService;
import com.admitflow.Common.ApiResponse;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Model.UserData;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.admitflow.Application.DTO.ReviewDocumentRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/v1/applications/{applicationId}/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<ApiResponse<DocumentResponse>> upload(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long applicationId,
            @RequestParam DocumentType docType,
            @RequestParam MultipartFile file) throws GeneralException, IOException {
        DocumentResponse saved = documentService.upload(applicationId, docType, file.getBytes(), actor);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Document uploaded", saved));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('APPLICANT','OFFICE_STAFF','ADMIN_STAFF','ADMISSIONS_IN_CHARGE','PRINCIPAL')")
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> list(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long applicationId) throws GeneralException {
        return ResponseEntity.ok(ApiResponse.ok(documentService.list(applicationId, actor)));
    }

    @PostMapping("/{docId}/verify")
    @PreAuthorize("hasAnyRole('OFFICE_STAFF','ADMIN_STAFF')")
    public ResponseEntity<ApiResponse<DocumentResponse>> review(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long applicationId,
            @PathVariable Long docId,
            @Valid @RequestBody ReviewDocumentRequest request) throws GeneralException {
        DocumentResponse saved = documentService.review(applicationId, docId, request, actor);
        return ResponseEntity.ok(ApiResponse.ok("Document checked", saved));
    }

    @GetMapping("/{docId}/file")
    @PreAuthorize("hasAnyRole('APPLICANT','OFFICE_STAFF','ADMIN_STAFF')")
    public ResponseEntity<byte[]> file(
            @AuthenticationPrincipal UserData actor,
            @PathVariable Long applicationId,
            @PathVariable Long docId) throws GeneralException {
        DocumentService.StoredFile file = documentService.readFile(applicationId, docId, actor);
        MediaType type = MediaType.IMAGE_JPEG;
        if (file.fileRef().endsWith(".pdf")) type = MediaType.APPLICATION_PDF;
        if (file.fileRef().endsWith(".png")) type = MediaType.IMAGE_PNG;
        return ResponseEntity.ok().contentType(type).body(file.content());
    }
}