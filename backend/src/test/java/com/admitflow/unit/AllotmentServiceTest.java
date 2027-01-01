package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import com.admitflow.AdmissionRules.DTO.SeatChoice;
import com.admitflow.AdmissionRules.Service.MeritService;
import com.admitflow.AdmissionRules.Service.SeatAllocationService;
import com.admitflow.Allotment.DTO.AllotmentCandidate;
import com.admitflow.Allotment.DTO.AllotmentDecision;
import com.admitflow.Allotment.Service.AllotmentService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AllotmentServiceTest {

    private final AllotmentService service = new AllotmentService(
            new MeritService(),
            new SeatAllocationService());

    @Test
    void run_producesIdenticalAllotmentForSameFiveApplicants() {

        // BRD R9, R10, R12 and Section 11: merit and allotment rules.

        var applicantA = candidate(
                1L, "96", "80", "80", "2008-06-28");

        var applicantB = candidate(
                2L, "95.50", "92", "94", "2007-06-28");

        var applicantC = candidate(
                3L, "95.50", "92", "94", "2008-06-28");

        var applicantD = candidate(
                4L, "95.50", "92", "89", "2007-06-28");

        var applicantE = candidate(
                5L, "95.50", "88", "95", "2007-06-28");

        var applicants = List.of(
                applicantE,
                applicantC,
                applicantA,
                applicantD,
                applicantB);

        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 2),
                2L, Map.of("OPEN", 1));

        var expected = List.of(
                new AllotmentDecision(
                        1L, 1, Optional.of(new SeatChoice(1L, "OPEN"))),
                new AllotmentDecision(
                        2L, 2, Optional.of(new SeatChoice(1L, "OPEN"))),
                new AllotmentDecision(
                        3L, 3, Optional.of(new SeatChoice(2L, "OPEN"))),
                new AllotmentDecision(
                        4L, 4, Optional.empty()),
                new AllotmentDecision(
                        5L, 5, Optional.empty()));

        var firstRun = service.run(applicants, vacantSeats);

        var secondRun = service.run(applicants, vacantSeats);

        var reorderedRun = service.run(
                List.of(
                        applicantB,
                        applicantD,
                        applicantE,
                        applicantA,
                        applicantC),
                vacantSeats);

        assertEquals(expected, firstRun);
        assertEquals(firstRun, secondRun);
        assertEquals(firstRun, reorderedRun);

        // The original seat matrix must remain unchanged.
        assertEquals(2, vacantSeats.get(1L).get("OPEN"));
        assertEquals(1, vacantSeats.get(2L).get("OPEN"));
    }

    private AllotmentCandidate candidate(
            Long applicationId,
            String cet,
            String mathematics,
            String physics,
            String dob) {

        var meritCandidate = new MeritCandidate(
                applicationId,
                new BigDecimal(cet),
                new BigDecimal(mathematics),
                new BigDecimal(physics),
                LocalDate.parse(dob));

        return new AllotmentCandidate(
                meritCandidate,
                "OPEN",
                Set.of("OPEN"),
                List.of(1L, 2L));
    }
}