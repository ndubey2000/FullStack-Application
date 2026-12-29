package com.admitflow.web;

import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Entity.ApplicantDocument;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Entity.DocumentType;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Application.Repo.DocumentRepo;
import com.admitflow.Institute.Entity.Institution;
import com.admitflow.Institute.Entity.InstitutionStatus;
import com.admitflow.Institute.Repo.InstitutionRepo;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdmitFlowTestSeed {

    private final InstitutionRepo institutionRepo;
    private final ApplicantRepo applicantRepo;
    private final ApplicationRepo applicationRepo;
    private final DocumentRepo documentRepo;

    public AdmitFlowTestSeed(
            InstitutionRepo institutionRepo,
            ApplicantRepo applicantRepo,
            ApplicationRepo applicationRepo,
            DocumentRepo documentRepo) {
        this.institutionRepo = institutionRepo;
        this.applicantRepo = applicantRepo;
        this.applicationRepo = applicationRepo;
        this.documentRepo = documentRepo;
    }

    public record SeededDocument(
            Long institutionId,
            Long applicationId,
            Long docId,
            String applicantEmail
    ) {}

    @Transactional
    public SeededDocument seedPendingDocument(DocumentType docType) {
        String code = "INST-" + System.nanoTime();
        Institution institution = new Institution(code, "Test Institute");
        institution.setStatus(InstitutionStatus.ACTIVE);
        institution = institutionRepo.saveAndFlush(institution);

        String email = "applicant-" + System.nanoTime() + "@example.test";
        Applicant applicant = applicantRepo.saveAndFlush(new Applicant(
                institution.getInstitutionId(),
                "Test Applicant",
                LocalDate.of(2005, 5, 10),
                "9876543210",
                email,
                "CET" + (System.nanoTime() % 1_000_000)
        ));

        Application application = applicationRepo.saveAndFlush(new Application(
                institution.getInstitutionId(),
                applicant.getApplicantId(),
                "APP" + (System.nanoTime() % 1_000_000),
                "OPEN"
        ));

        ApplicantDocument doc = documentRepo.saveAndFlush(
                new ApplicantDocument(application.getApplicationId(), docType, "test-ref.pdf")
        );

        return new SeededDocument(
                institution.getInstitutionId(),
                application.getApplicationId(),
                doc.getDocId(),
                email
        );
    }
}