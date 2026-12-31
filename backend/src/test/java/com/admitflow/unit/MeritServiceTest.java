package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import com.admitflow.AdmissionRules.Service.MeritService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MeritServiceTest {

    private final MeritService service = new MeritService();

    @Test
    void sortByMerit_prioritisesHigherCetPercentile() {
        var applicantA = candidate(
                1L, "91.32", "80", "80", "2008-06-28");

        var applicantB = candidate(
                2L, "83.54", "95", "95", "2007-06-28");

        assertEquals(
                List.of(applicantA, applicantB),
                service.sortByMerit(List.of(applicantB, applicantA)));
    }

    @Test
    void sortByMerit_prioritisesHigherMathematicsWhenCetIsEqual() {
        var applicantA = candidate(
                1L, "95.50", "92", "80", "2008-06-28");

        var applicantB = candidate(
                2L, "95.50", "88", "95", "2007-06-28");

        assertEquals(
                List.of(applicantA, applicantB),
                service.sortByMerit(List.of(applicantB, applicantA)));
    }

    @Test
    void sortByMerit_prioritisesHigherPhysicsWhenCetAndMathematicsAreEqual() {
        var applicantA = candidate(
                1L, "95.50", "92", "94", "2008-06-28");

        var applicantB = candidate(
                2L, "95.50", "92", "89", "2007-06-28");

        assertEquals(
                List.of(applicantA, applicantB),
                service.sortByMerit(List.of(applicantB, applicantA)));
    }

    @Test
    void sortByMerit_prioritisesOlderApplicantWhenAllScoresAreEqual() {
        var applicantA = candidate(
                1L, "95.50", "92", "94", "2007-06-28");

        var applicantB = candidate(
                2L, "95.50", "92", "94", "2008-06-28");

        assertEquals(
                List.of(applicantA, applicantB),
                service.sortByMerit(List.of(applicantB, applicantA)));
    }

    private MeritCandidate candidate(
            Long applicationId,
            String cet,
            String mathematics,
            String physics,
            String dob) {

        return new MeritCandidate(
                applicationId,
                new BigDecimal(cet),
                new BigDecimal(mathematics),
                new BigDecimal(physics),
                LocalDate.parse(dob));
    }
}