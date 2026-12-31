package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.admitflow.AdmissionRules.Service.EligibilityService;
import com.admitflow.Application.Entity.DocumentStatus;
import com.admitflow.Application.Entity.DocumentType;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EligibilityServiceTest {

    @Test
    void missingRequiredDocuments_reportsMissingDomicileForOpenApplicant() {
        // BRD Section 11, Rule 4: every applicant must provide domicile proof.
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(DocumentType.DOMICILE_CERTIFICATE),
                service.missingRequiredDocuments("OPEN", uploadedDocuments));
    }

    @Test
    void missingRequiredDocuments_reportsMissingCasteDocumentsForObcApplicant() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(
                        DocumentType.CASTE_CERTIFICATE,
                        DocumentType.CASTE_VALIDITY),
                service.missingRequiredDocuments("OBC", uploadedDocuments));
    }

    @Test
    void missingRequiredDocuments_reportsMissingEwsCertificateForEwsApplicant() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(DocumentType.EWS_CERTIFICATE),
                service.missingRequiredDocuments("EWS", uploadedDocuments));
    }

    @Test
    void unverifiedRequiredDocuments_reportsPendingAndRejectedDocuments() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.PENDING,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.REJECTED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(
                        DocumentType.CET_SCORE_CARD,
                        DocumentType.DOMICILE_CERTIFICATE),
                service.unverifiedRequiredDocuments("OPEN", uploadedDocuments));

                // BRD R7: applicants with unverified mandatory documents cannot enter a round.
        assertEquals(
                Set.of(),
                service.documentEligibleSeatCategories(
                        "OPEN", uploadedDocuments));
    }

    @Test
    void unverifiedRequiredDocuments_returnsEmptyWhenAllRequiredDocumentsAreVerified() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(),
                service.unverifiedRequiredDocuments("OPEN", uploadedDocuments));
    }

    @Test
        void unverifiedRequiredDocuments_reportsMissingMandatoryDocument() {

        // BRD Section 11, Rule 4: marksheets and CET scorecard are mandatory.
        var uploadedDocuments = Map.of(
                    DocumentType.DOMICILE_CERTIFICATE,
                    DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
            Set.of(
                    DocumentType.MARKSHEETS,
                    DocumentType.CET_SCORE_CARD),
            service.unverifiedRequiredDocuments(
                    "OPEN", uploadedDocuments));
        }

    @Test
    void documentEligibleSeatCategories_allowsSebcWithoutValidityForOpenSeats() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED,
                DocumentType.CASTE_CERTIFICATE, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of("OPEN"),
                service.documentEligibleSeatCategories("SEBC", uploadedDocuments));
    }

    @Test
    void documentEligibleSeatCategories_allowsSebcWithVerifiedValidityForBothCategories() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED,
                DocumentType.CASTE_CERTIFICATE, DocumentStatus.VERIFIED,
                DocumentType.CASTE_VALIDITY, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of("OPEN", "SEBC"),
                service.documentEligibleSeatCategories("SEBC", uploadedDocuments));
    }

    @Test
    void documentEligibleSeatCategories_excludesSebcWithMissingDomicile() {
        var uploadedDocuments = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.CASTE_CERTIFICATE, DocumentStatus.VERIFIED);

        var service = new EligibilityService();

        assertEquals(
                Set.of(),
                service.documentEligibleSeatCategories("SEBC", uploadedDocuments));
    }

    @Test
    void validateMeritData_reportsMissingFields() {
        var service = new EligibilityService();

        var errors = service.validateMeritData(
                null,
                null,
                null,
                null);

        assertEquals(
                Map.of(
                        "cetPercentile", "CET percentile is missing",
                        "mathematicsPercentile", "Mathematics percentile is missing",
                        "physicsPercentile", "Physics percentile is missing",
                        "dob", "Date of birth is missing"),
                errors);
    }

    @Test
    void validateMeritData_reportsInvalidFields() {
        var service = new EligibilityService();

        var errors = service.validateMeritData(
                new BigDecimal("105"),
                new BigDecimal("-5"),
                new BigDecimal("110"),
                LocalDate.now().plusDays(1));

        assertEquals(
                Map.of(
                        "cetPercentile", "CET percentile must be between 0 and 100",
                        "mathematicsPercentile", "Mathematics percentile must be between 0 and 100",
                        "physicsPercentile", "Physics percentile must be between 0 and 100",
                        "dob", "Date of birth must be in the past"),
                errors);
    }

    @Test
    void validateMeritData_acceptsValidScoresWithoutMinimumCutoff() {
        var service = new EligibilityService();

        var errors = service.validateMeritData(
                new BigDecimal("0"),
                new BigDecimal("91.32"),
                new BigDecimal("100"),
                LocalDate.of(2008, 6, 28));

        assertEquals(Map.of(), errors);
    }
    @Test
        void validateBranchPreferences_refusesMoreThanFiveBranches() {
        var service = new EligibilityService();

        var errors = service.validateBranchPreferences(
                    List.of(1L, 2L, 3L, 4L, 5L, 6L),
                    Set.of(1L, 2L, 3L, 4L, 5L, 6L));

        assertEquals(
                    List.of("Select no more than five branches"),
                    errors);
        }

        @Test
        void validateBranchPreferences_refusesDuplicateBranches() {
        var service = new EligibilityService();

        var errors = service.validateBranchPreferences(
                List.of(1L, 2L, 1L),
                Set.of(1L, 2L, 3L));

        assertEquals(
                List.of("Branch preferences must not contain duplicates"),
                errors);
        }

        @Test
        void validateBranchPreferences_refusesBranchFromAnotherInstitution() {
        var service = new EligibilityService();

        var errors = service.validateBranchPreferences(
                List.of(1L, 7L),
                Set.of(1L, 2L, 3L, 4L, 5L, 6L));

        assertEquals(
                List.of("Branch preference does not belong to this institution"),
                errors);
        }

        @Test
        void validateBranchPreferences_acceptsFiveValidBranches() {
        var service = new EligibilityService();

        var errors = service.validateBranchPreferences(
                List.of(3L, 1L, 5L, 2L, 4L),
                Set.of(1L, 2L, 3L, 4L, 5L, 6L));

        assertEquals(List.of(), errors);
        }

        @Test
        void evaluate_approvesApplicantWhenAllRequirementsAreSatisfied() {
        var service = new EligibilityService();

        var documents = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED);

        var result = service.evaluate(
                "OPEN",
                new BigDecimal("91.32"),
                new BigDecimal("90"),
                new BigDecimal("85"),
                LocalDate.of(2008, 6, 28),
                List.of(1L, 2L),
                Set.of(1L, 2L, 3L),
                documents);

        assertTrue(result.eligible());
        assertEquals(Set.of("OPEN"), result.eligibleSeatCategories());
        assertEquals(List.of(), result.reasons());
        }

        @Test
        void evaluate_reportsMissingScoreAndDocument() {
        var service = new EligibilityService();

        var documents = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED);

        var result = service.evaluate(
                "OPEN",
                new BigDecimal("91.32"),
                null,
                new BigDecimal("85"),
                LocalDate.of(2008, 6, 28),
                List.of(1L, 2L),
                Set.of(1L, 2L, 3L),
                documents);

        assertFalse(result.eligible());
        assertEquals(Set.of(), result.eligibleSeatCategories());

        assertTrue(result.reasons().contains(
                "Mathematics percentile is missing"));

        assertTrue(result.reasons().contains(
                "DOMICILE_CERTIFICATE is missing"));
        }

        @Test
        void evaluate_allowsSebcWithoutValidityForOpenSeatsOnly() {
        var service = new EligibilityService();

        var documents = Map.of(
                DocumentType.MARKSHEETS, DocumentStatus.VERIFIED,
                DocumentType.CET_SCORE_CARD, DocumentStatus.VERIFIED,
                DocumentType.DOMICILE_CERTIFICATE, DocumentStatus.VERIFIED,
                DocumentType.CASTE_CERTIFICATE, DocumentStatus.VERIFIED);

        var result = service.evaluate(
                "SEBC",
                new BigDecimal("91.32"),
                new BigDecimal("90"),
                new BigDecimal("85"),
                LocalDate.of(2008, 6, 28),
                List.of(1L, 2L),
                Set.of(1L, 2L, 3L),
                documents);

        assertTrue(result.eligible());
        assertEquals(Set.of("OPEN"), result.eligibleSeatCategories());
        assertEquals(List.of(), result.reasons());
        }

        @Test
        void validateRawCetPercentile_reportsMarksInsteadOfPercentile() {

        EligibilityService service = new EligibilityService();

        assertEquals(
                Map.of("cetPercentile", "CET percentile has an incorrect format"),
                service.validateRawCetPercentile("595/600"));
        }

        @Test
        void validateRawCetPercentile_reportsBlankPercentile() {

        EligibilityService service = new EligibilityService();

        assertEquals(
                Map.of("cetPercentile", "CET percentile is missing"),
                service.validateRawCetPercentile(""));
        }

        @Test
        void validateRawCetPercentile_acceptsValidPercentile() {

        EligibilityService service = new EligibilityService();

        assertTrue(service.validateRawCetPercentile("91.32").isEmpty());
        }
}