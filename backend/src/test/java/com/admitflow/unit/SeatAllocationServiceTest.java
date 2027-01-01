package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.admitflow.AdmissionRules.DTO.SeatChoice;
import com.admitflow.AdmissionRules.Service.SeatAllocationService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SeatAllocationServiceTest {

    private final SeatAllocationService service =
            new SeatAllocationService();

    @Test
    void chooseSeat_prioritisesOpenBeforeReservedCategory() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 2, "OBC", 3));

        var result = service.chooseSeat(
                "OBC",
                Set.of("OPEN", "OBC"),
                List.of(1L),
                vacantSeats);

        assertEquals(
                Optional.of(new SeatChoice(1L, "OPEN")),
                result);
    }

    @Test
    void chooseSeat_usesOwnCategoryWhenOpenIsUnavailable() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 0, "OBC", 2));

        var result = service.chooseSeat(
                "OBC",
                Set.of("OPEN", "OBC"),
                List.of(1L),
                vacantSeats);

        assertEquals(
                Optional.of(new SeatChoice(1L, "OBC")),
                result);
    }

    @Test
    void chooseSeat_prioritisesHigherBranchPreference() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 0, "OBC", 1),
                2L, Map.of("OPEN", 3, "OBC", 2));

        var result = service.chooseSeat(
                "OBC",
                Set.of("OPEN", "OBC"),
                List.of(1L, 2L),
                vacantSeats);

        assertEquals(
                Optional.of(new SeatChoice(1L, "OBC")),
                result);
    }

    @Test
    void chooseSeat_movesToNextPreferenceWhenSeatsAreUnavailable() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 0, "OBC", 0),
                2L, Map.of("OPEN", 2, "OBC", 1));

        var result = service.chooseSeat(
                "OBC",
                Set.of("OPEN", "OBC"),
                List.of(1L, 2L),
                vacantSeats);

        assertEquals(
                Optional.of(new SeatChoice(2L, "OPEN")),
                result);
    }

    @Test
    void chooseSeat_refusesCategoriesApplicantDoesNotQualifyFor() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 0, "SC", 5, "SEBC", 2));

        var result = service.chooseSeat(
                "SEBC",
                Set.of("OPEN"),
                List.of(1L),
                vacantSeats);

        assertEquals(Optional.empty(), result);
    }

    @Test
    void chooseSeat_excludesManagementSeats() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 0, "MGMT", 5));

        var result = service.chooseSeat(
                "MGMT",
                Set.of("MGMT"),
                List.of(1L),
                vacantSeats);

        assertEquals(Optional.empty(), result);
    }

    @Test
    void chooseSeat_refusesIneligibleApplicant() {
        var vacantSeats = Map.of(
                1L, Map.of("OPEN", 5));

        var result = service.chooseSeat(
                "OPEN",
                Set.of(),
                List.of(1L),
                vacantSeats);

        assertEquals(Optional.empty(), result);
    }

    @Test
    void chooseSeat_keepsReservationCategoriesSeparate() {

        SeatAllocationService service = new SeatAllocationService();

        Map<Long, Map<String, Integer>> vacantSeats = Map.of(
                1L, Map.of(
                        "OPEN", 0,
                        "NT-B", 1,
                        "NT-C", 1,
                        "NT-D", 1,
                        "VJ", 1));

        for (String category : List.of("NT-B", "NT-C", "NT-D", "VJ")) {

            assertEquals(
                    new SeatChoice(1L, category),
                    service.chooseSeat(
                            category,
                            Set.of("OPEN", category),
                            List.of(1L),
                            vacantSeats).orElseThrow());
        }
    }

    @Test
    void chooseSeat_doesNotUseAnotherReservedCategory() {

        SeatAllocationService service = new SeatAllocationService();

        Map<Long, Map<String, Integer>> vacantSeats = Map.of(
                1L, Map.of(
                        "OPEN", 0,
                        "NT-B", 0,
                        "NT-C", 3,
                        "NT-D", 2,
                        "VJ", 4));

        assertTrue(service.chooseSeat(
                "NT-B",
                Set.of("OPEN", "NT-B"),
                List.of(1L),
                vacantSeats).isEmpty());
    }
}