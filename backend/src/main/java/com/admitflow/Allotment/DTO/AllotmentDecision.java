package com.admitflow.Allotment.DTO;

import com.admitflow.AdmissionRules.DTO.SeatChoice;
import java.util.Optional;

public record AllotmentDecision(
        Long applicationId,
        int rank,
        Optional<SeatChoice> seatChoice) {
}