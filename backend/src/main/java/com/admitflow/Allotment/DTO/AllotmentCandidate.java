package com.admitflow.Allotment.DTO;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import java.util.List;
import java.util.Set;

public record AllotmentCandidate(
        MeritCandidate meritCandidate,
        String category,
        Set<String> eligibleSeatCategories,
        List<Long> branchPreferences) {

    public AllotmentCandidate {
        eligibleSeatCategories = Set.copyOf(eligibleSeatCategories);
        branchPreferences = List.copyOf(branchPreferences);
    }
}