package com.admitflow.Allotment.Service;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import com.admitflow.AdmissionRules.DTO.SeatChoice;
import com.admitflow.AdmissionRules.Service.MeritService;
import com.admitflow.AdmissionRules.Service.SeatAllocationService;
import com.admitflow.Allotment.DTO.AllotmentCandidate;
import com.admitflow.Allotment.DTO.AllotmentDecision;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class AllotmentService {

    private final MeritService meritService;
    private final SeatAllocationService seatAllocationService;

    public AllotmentService(
            MeritService meritService,
            SeatAllocationService seatAllocationService) {

        this.meritService = meritService;
        this.seatAllocationService = seatAllocationService;
    }

    public List<AllotmentDecision> run(
            List<AllotmentCandidate> applicants,
            Map<Long, Map<String, Integer>> vacantSeats) {

        Map<Long, AllotmentCandidate> candidatesById = new HashMap<>();

        List<MeritCandidate> meritCandidates = new ArrayList<>();

        for (AllotmentCandidate applicant : applicants) {

            if (applicant.eligibleSeatCategories().isEmpty()) {
                continue;
            }

            Long applicationId =
                    applicant.meritCandidate().applicationId();

            if (candidatesById.putIfAbsent(applicationId, applicant) != null) {

                throw new IllegalArgumentException(
                        "Duplicate application in allotment input");
            }

            meritCandidates.add(applicant.meritCandidate());
        }

        List<MeritCandidate> sortedCandidates =
                meritService.sortByMerit(meritCandidates);

        validateExactTies(sortedCandidates);

        Map<Long, Map<String, Integer>> remainingSeats = new HashMap<>();

        vacantSeats.forEach((branchId, categorySeats) ->
                remainingSeats.put(
                        branchId,
                        new HashMap<>(categorySeats)));

        List<AllotmentDecision> decisions = new ArrayList<>();

        int rank = 1;

        for (MeritCandidate meritCandidate : sortedCandidates) {

            AllotmentCandidate applicant =
                    candidatesById.get(meritCandidate.applicationId());

            Optional<SeatChoice> selectedSeat =
                    seatAllocationService.chooseSeat(
                            applicant.category(),
                            applicant.eligibleSeatCategories(),
                            applicant.branchPreferences(),
                            remainingSeats);

            if (selectedSeat.isPresent()) {

                SeatChoice seat = selectedSeat.get();

                Map<String, Integer> branchSeats =
                        remainingSeats.get(seat.branchId());

                branchSeats.put(
                        seat.category(),
                        branchSeats.get(seat.category()) - 1);
            }

            decisions.add(new AllotmentDecision(
                    meritCandidate.applicationId(),
                    rank,
                    selectedSeat));

            rank++;
        }

        return List.copyOf(decisions);
    }

    private void validateExactTies(
            List<MeritCandidate> sortedCandidates) {

        for (int i = 1; i < sortedCandidates.size(); i++) {

            MeritCandidate previous = sortedCandidates.get(i - 1);
            MeritCandidate current = sortedCandidates.get(i);

            boolean exactTie =
                    previous.cetPercentile()
                            .compareTo(current.cetPercentile()) == 0
                    && previous.mathematicsPercentile()
                            .compareTo(current.mathematicsPercentile()) == 0
                    && previous.physicsPercentile()
                            .compareTo(current.physicsPercentile()) == 0
                    && previous.dob().equals(current.dob());

            if (exactTie) {
                throw new IllegalArgumentException(
                        "Exact merit tie requires an approved tie-breaking rule");
            }
        }
    }
}