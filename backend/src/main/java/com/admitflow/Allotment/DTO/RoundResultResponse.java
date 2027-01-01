package com.admitflow.Allotment.DTO;

import java.math.BigDecimal;

public record RoundResultResponse(
        Long applicationId,
        String applicationNo,
        int rank,
        BigDecimal cetPercentile,
        Long branchId,
        String seatCategory,
        String status,
        String reason) {
}