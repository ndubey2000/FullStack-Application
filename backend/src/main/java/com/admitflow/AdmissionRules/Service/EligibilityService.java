package com.admitflow.AdmissionRules.Service;

import com.admitflow.AdmissionRules.DTO.EligibilityResult;
import com.admitflow.Application.Entity.DocumentStatus;
import com.admitflow.Application.Entity.DocumentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class EligibilityService {

    private static final Set<String> RESERVED_CATEGORIES = Set.of(
            "SC", "ST", "OBC", "VJ",
            "NT-B", "NT-C", "NT-D", "SEBC", "VJ_NT");

    private boolean isSupportedCategory(String category) {
        return category != null
                && !"VJ_NT".equals(category)
                && ("OPEN".equals(category)
                || "EWS".equals(category)
                || RESERVED_CATEGORIES.contains(category));
    }

    private Set<DocumentType> requiredDocuments(String category) {

        Set<DocumentType> requiredDocuments = EnumSet.of(
                DocumentType.MARKSHEETS,
                DocumentType.CET_SCORE_CARD,
                DocumentType.DOMICILE_CERTIFICATE);

        if (category != null && RESERVED_CATEGORIES.contains(category)) {
            requiredDocuments.add(DocumentType.CASTE_CERTIFICATE);
            requiredDocuments.add(DocumentType.CASTE_VALIDITY);
        } else if ("EWS".equals(category)) {
            requiredDocuments.add(DocumentType.EWS_CERTIFICATE);
        }

        return requiredDocuments;
    }

    public Set<DocumentType> missingRequiredDocuments(
            String category,
            Map<DocumentType, DocumentStatus> uploadedDocuments) {

        Set<DocumentType> missingDocuments = requiredDocuments(category);

        missingDocuments.removeAll(uploadedDocuments.keySet());

        return missingDocuments;
    }

    public Set<DocumentType> unverifiedRequiredDocuments(
            String category,
            Map<DocumentType, DocumentStatus> uploadedDocuments) {

        Set<DocumentType> unverifiedDocuments = requiredDocuments(category);

        unverifiedDocuments.removeIf(document ->
                uploadedDocuments.get(document) == DocumentStatus.VERIFIED);

        return unverifiedDocuments;
    }

    public Set<String> documentEligibleSeatCategories(
            String category,
            Map<DocumentType, DocumentStatus> uploadedDocuments) {

        if (!isSupportedCategory(category)) {
            return Set.of();
        }

        Set<DocumentType> unverifiedDocuments =
                unverifiedRequiredDocuments(category, uploadedDocuments);

        if (unverifiedDocuments.isEmpty()) {
            if ("OPEN".equals(category)) {
                return Set.of("OPEN");
            }

            return Set.of("OPEN", category);
        }

        if ("SEBC".equals(category)
                && unverifiedDocuments.equals(Set.of(DocumentType.CASTE_VALIDITY))
                && !uploadedDocuments.containsKey(DocumentType.CASTE_VALIDITY)) {

            return Set.of("OPEN");
        }

        return Set.of();
    }

    public Map<String, String> validateMeritData(
            BigDecimal cetPercentile,
            BigDecimal mathematicsPercentile,
            BigDecimal physicsPercentile,
            LocalDate dob) {

        Map<String, String> errors = new LinkedHashMap<>();

        validatePercentile(
                cetPercentile, "cetPercentile", "CET percentile", errors);

        validatePercentile(
                mathematicsPercentile, "mathematicsPercentile",
                "Mathematics percentile", errors);

        validatePercentile(
                physicsPercentile, "physicsPercentile",
                "Physics percentile", errors);

        if (dob == null) {
            errors.put("dob", "Date of birth is missing");
        } else if (!dob.isBefore(LocalDate.now())) {
            errors.put("dob", "Date of birth must be in the past");
        }

        return errors;
    }

    private void validatePercentile(
            BigDecimal percentile,
            String field,
            String label,
            Map<String, String> errors) {

        if (percentile == null) {
            errors.put(field, label + " is missing");
        } else if (percentile.compareTo(BigDecimal.ZERO) < 0
                || percentile.compareTo(BigDecimal.valueOf(100)) > 0) {

            errors.put(field, label + " must be between 0 and 100");
        }
    }

    public List<String> validateBranchPreferences(
            List<Long> branchPreferences,
            Set<Long> institutionBranchIds) {

        List<String> errors = new ArrayList<>();

        if (branchPreferences == null) {
            return List.of("Branch preferences are missing");
        }

        if (branchPreferences.size() > 5) {
            errors.add("Select no more than five branches");
        }

        if (new HashSet<>(branchPreferences).size()
                != branchPreferences.size()) {

            errors.add("Branch preferences must not contain duplicates");
        }

        for (Long branchId : branchPreferences) {
            if (branchId == null
                    || institutionBranchIds == null
                    || !institutionBranchIds.contains(branchId)) {

                errors.add(
                        "Branch preference does not belong to this institution");
                break;
            }
        }

        return errors;
    }

    public EligibilityResult evaluate(
            String category,
            BigDecimal cetPercentile,
            BigDecimal mathematicsPercentile,
            BigDecimal physicsPercentile,
            LocalDate dob,
            List<Long> branchPreferences,
            Set<Long> institutionBranchIds,
            Map<DocumentType, DocumentStatus> uploadedDocuments) {

        List<String> reasons = new ArrayList<>();

        reasons.addAll(validateMeritData(
                cetPercentile,
                mathematicsPercentile,
                physicsPercentile,
                dob).values());

        reasons.addAll(validateBranchPreferences(
                branchPreferences,
                institutionBranchIds));

        if (uploadedDocuments == null) {
            uploadedDocuments = Map.of();
        }

        Set<String> eligibleCategories =
                documentEligibleSeatCategories(category, uploadedDocuments);

        if (!isSupportedCategory(category)) {
            reasons.add("Unsupported or ambiguous category");
        } else if (eligibleCategories.isEmpty()) {
            for (DocumentType document :
                    unverifiedRequiredDocuments(category, uploadedDocuments)) {

                DocumentStatus status = uploadedDocuments.get(document);

                if (status == null) {
                    reasons.add(document.name() + " is missing");
                } else if (status == DocumentStatus.PENDING) {
                    reasons.add(document.name() + " is pending verification");
                } else if (status == DocumentStatus.REJECTED) {
                    reasons.add(document.name() + " is rejected");
                }
            }
        }

        if (!reasons.isEmpty()) {
            return new EligibilityResult(Set.of(), reasons);
        }

        return new EligibilityResult(eligibleCategories, reasons);
    }

    public Map<String, String> validateRawCetPercentile(String rawValue) {

    Map<String, String> errors = new LinkedHashMap<>();

    if (rawValue == null || rawValue.isBlank()) {
        errors.put("cetPercentile", "CET percentile is missing");
        return errors;
    }

    try {
        BigDecimal percentile = new BigDecimal(rawValue.trim());

        validatePercentile(
                percentile, "cetPercentile", "CET percentile", errors);

    } catch (NumberFormatException exception) {
        errors.put("cetPercentile", "CET percentile has an incorrect format");
    }

    return errors;
}
}