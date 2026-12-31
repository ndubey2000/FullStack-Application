package com.admitflow.AdmissionRules.DTO;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MeritCandidate(
        Long applicationId,
        BigDecimal cetPercentile,
        BigDecimal mathematicsPercentile,
        BigDecimal physicsPercentile,
        LocalDate dob) {
}