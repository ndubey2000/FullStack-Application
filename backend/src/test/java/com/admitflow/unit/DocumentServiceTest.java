package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.admitflow.Application.DTO.DocumentResponse;
import com.admitflow.Application.DTO.ReviewDocumentRequest;
import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Entity.ApplicantDocument;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Entity.DocumentStatus;
import com.admitflow.Application.Entity.DocumentType;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Application.Repo.DocumentRepo;
import com.admitflow.Application.Service.ApplicationService;
import com.admitflow.Application.Service.DocumentService;
import com.admitflow.Application.Service.DocumentStorage;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

class DocumentServiceTest {

    private static final byte[] PDF = "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path folder;

    private final UserData applicant = user(1L, "riya@example.com", Role.APPLICANT);
    private final UserData clerk = user(1L, "clerk@example.com", Role.OFFICE_STAFF);
    private final UserData otherCollegeClerk = user(2L, "clerk@other.com", Role.OFFICE_STAFF);

    private DocumentRepo documentRepo;
    private ApplicantDocument document;
    private DocumentService service;

    @BeforeEach
    void setUp() {
        ApplicantRepo applicantRepo = mock(ApplicantRepo.class);
        ApplicationRepo applicationRepo = mock(ApplicationRepo.class);
        documentRepo = mock(DocumentRepo.class);
        document = new ApplicantDocument(10L, DocumentType.MARKSHEETS, "file.pdf");

        when(applicationRepo.findByApplicationIdAndInstitutionId(10L, 1L))
                .thenReturn(Optional.of(new Application(1L, 5L, "APP000005", "OPEN")));
        when(applicantRepo.findById(5L)).thenReturn(Optional.of(new Applicant(
                1L, "Riya Test", LocalDate.of(2008, 6, 28), "9876543210", "riya@example.com", "TEST001")));
        when(documentRepo.findByDocIdAndApplicationId(20L, 10L)).thenReturn(Optional.of(document));
        when(documentRepo.findByDocIdAndApplicationIdForUpdate(20L, 10L)).thenReturn(Optional.of(document));
        when(documentRepo.save(any())).thenAnswer(call -> call.getArgument(0));

        service = new DocumentService(
                new ApplicationService(applicantRepo, applicationRepo),
                documentRepo,
                new DocumentStorage(folder.toString()));
    }

    @Test
    void upload_startsAsPending() throws GeneralException {
        assertEquals("PENDING", service.upload(10L, DocumentType.MARKSHEETS, PDF, applicant).status());
    }

    @Test
    void upload_refusesFileThatIsNotPdfOrPhoto() {
        byte[] notPdf = "not a pdf".getBytes(StandardCharsets.US_ASCII);
        assertRefused("400:", () -> service.upload(10L, DocumentType.MARKSHEETS, notPdf, applicant));
    }

    @Test
    void upload_canBeRepeatedOnlyAfterRejection() throws GeneralException {
        when(documentRepo.findByApplicationIdOrderByDocIdAsc(10L)).thenReturn(List.of(document));
        assertRefused("409:", () -> service.upload(10L, DocumentType.MARKSHEETS, PDF, applicant));

        document.reject("Photo is blurred");
        assertEquals("PENDING", service.upload(10L, DocumentType.MARKSHEETS, PDF, applicant).status());
    }

    @Test
    void review_verifiesDocument() throws GeneralException {
        assertEquals("VERIFIED", review(DocumentStatus.VERIFIED, null, clerk).status());
    }

    @Test
    void review_rejectsDocumentWithReason() throws GeneralException {
        var saved = review(DocumentStatus.REJECTED, "Photo is blurred", clerk);

        assertEquals("REJECTED", saved.status());
        assertEquals("Photo is blurred", saved.rejectionReason());
    }

    @Test
    void review_refusesRejectionWithoutReason() {
        assertRefused("400:", () -> review(DocumentStatus.REJECTED, null, clerk));
        assertRefused("400:", () -> review(DocumentStatus.REJECTED, "   ", clerk));
        assertEquals(DocumentStatus.PENDING, document.getStatus());
    }

    @Test
    void review_refusesDocumentAlreadyChecked() {
        document.verify();
        assertRefused("409:", () -> review(DocumentStatus.REJECTED, "Too late", clerk));
    }

    @Test
    void review_hidesDocumentFromAnotherInstitution() {
        assertRefused("404:", () -> review(DocumentStatus.VERIFIED, null, otherCollegeClerk));
        assertEquals(DocumentStatus.PENDING, document.getStatus());
    }

    private DocumentResponse review(DocumentStatus status, String reason, UserData actor) throws GeneralException {
        return service.review(10L, 20L, new ReviewDocumentRequest(status, reason), actor);
    }

    private void assertRefused(String expected, Executable action) {
        GeneralException error = assertThrows(GeneralException.class, action);
        assertTrue(error.getMessage().startsWith(expected));
    }

    private static UserData user(Long institutionId, String email, Role role) {
        return new UserData(new Users(institutionId, email, "hash", role));
    }
}