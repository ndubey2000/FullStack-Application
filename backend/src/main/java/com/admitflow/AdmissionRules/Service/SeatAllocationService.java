package com.admitflow.AdmissionRules.Service;

import com.admitflow.AdmissionRules.DTO.SeatChoice;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class SeatAllocationService {

    private static final Set<String> RESERVED_CATEGORIES = Set.of(
            "SC", "ST", "OBC", "VJ",
            "NT-B", "NT-C", "NT-D", "SEBC", "EWS");

    public Optional<SeatChoice> chooseSeat(
            String category,
            Set<String> eligibleCategories,
            List<Long> branchPreferences,
            Map<Long, Map<String, Integer>> vacantSeats) {

        if (category == null
                || (!"OPEN".equals(category)
                && !RESERVED_CATEGORIES.contains(category))) {

            return Optional.empty();
        }

        if (eligibleCategories == null || eligibleCategories.isEmpty()) {
            return Optional.empty();
        }

        for (Long branchId : branchPreferences) {

            if (branchId == null) {
                continue;
            }

            Map<String, Integer> branchSeats = vacantSeats.get(branchId);

            if (branchSeats == null) {
                continue;
            }

            if (eligibleCategories.contains("OPEN")
                    && hasVacantSeat(branchSeats, "OPEN")) {

                return Optional.of(new SeatChoice(branchId, "OPEN"));
            }

            if (RESERVED_CATEGORIES.contains(category)
                    && eligibleCategories.contains(category)
                    && hasVacantSeat(branchSeats, category)) {

                return Optional.of(new SeatChoice(branchId, category));
            }
        }

        return Optional.empty();
    }

    private boolean hasVacantSeat(
            Map<String, Integer> branchSeats,
            String category) {

        Integer vacancies = branchSeats.get(category);

        return vacancies != null && vacancies > 0;
    }
}