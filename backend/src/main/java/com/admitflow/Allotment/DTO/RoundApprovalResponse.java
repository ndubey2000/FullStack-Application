package com.admitflow.Allotment.DTO;

import java.time.OffsetDateTime;

public record RoundApprovalResponse(
        Long roundId,
        String status,
        Long approvedBy,
        OffsetDateTime approvedAt) {
}