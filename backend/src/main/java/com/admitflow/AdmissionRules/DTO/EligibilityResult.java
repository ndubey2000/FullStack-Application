package com.admitflow.AdmissionRules.DTO;

import java.util.List;
import java.util.Set;

public record EligibilityResult(
        Set<String> eligibleSeatCategories,
        List<String> reasons) {

    public EligibilityResult {
        eligibleSeatCategories = Set.copyOf(eligibleSeatCategories);
        reasons = List.copyOf(reasons);
    }

    public boolean eligible() {
        return reasons.isEmpty() && !eligibleSeatCategories.isEmpty();
    }
}