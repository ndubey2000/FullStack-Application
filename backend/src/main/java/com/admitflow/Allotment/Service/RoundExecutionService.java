package com.admitflow.Allotment.Service;

import com.admitflow.Allotment.DTO.AllotmentCandidate;
import com.admitflow.Allotment.DTO.AllotmentDecision;
import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Entity.AllotmentRecord;
import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Entity.MeritRecord;
import com.admitflow.Allotment.Entity.SeatMatrix;
import com.admitflow.Allotment.Repo.AllotmentRecordRepo;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.MeritRecordRepo;
import com.admitflow.Allotment.Repo.SeatMatrixRepo;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RoundExecutionService {

    private final AllotmentRoundRepo roundRepo;
    private final SeatMatrixRepo seatMatrixRepo;
    private final MeritRecordRepo meritRecordRepo;
    private final AllotmentRecordRepo allotmentRecordRepo;
    private final ApplicationRepo applicationRepo;
    private final AllotmentService allotmentService;

    public RoundExecutionService(
            AllotmentRoundRepo roundRepo,
            SeatMatrixRepo seatMatrixRepo,
            MeritRecordRepo meritRecordRepo,
            AllotmentRecordRepo allotmentRecordRepo,
            ApplicationRepo applicationRepo,
            AllotmentService allotmentService) {

        this.roundRepo = roundRepo;
        this.seatMatrixRepo = seatMatrixRepo;
        this.meritRecordRepo = meritRecordRepo;
        this.allotmentRecordRepo = allotmentRecordRepo;
        this.applicationRepo = applicationRepo;
        this.allotmentService = allotmentService;
    }

    @Transactional(rollbackFor = GeneralException.class)
    public List<RoundResultResponse> runPrepared(
            Long roundId,
            UserData actor,
            List<AllotmentCandidate> candidates)
            throws GeneralException {

        if (actor == null || actor.getUserId() == null) {
            throw new GeneralException("401:Authentication required");
        }

        if (actor.getRole() != Role.ADMIN_STAFF
                && actor.getRole() != Role.ADMISSIONS_IN_CHARGE) {
            throw new GeneralException(
                    "403:You cannot execute allotment rounds");
        }

        Long institutionId = actor.getInstitutionId();

        AllotmentRound round = roundRepo
                .findByRoundIdAndInstitutionIdForUpdate(
                        roundId, institutionId)
                .orElseThrow(() ->
                        new GeneralException("404:Round not found"));

        if ("PROVISIONAL".equals(round.getStatus())
                || "APPROVED".equals(round.getStatus())) {

            return meritRecordRepo.findResultsForInstitution(
                    roundId, institutionId);
        }

        if (!"DRAFT".equals(round.getStatus())) {
            throw new GeneralException(
                    "409:This round cannot be executed");
        }

        Set<Long> institutionApplicationIds = applicationRepo
                .findByInstitutionIdOrderByApplicationIdDesc(
                        institutionId)
                .stream()
                .map(Application::getApplicationId)
                .collect(Collectors.toSet());

        Map<Long, AllotmentCandidate> candidateById =
                new HashMap<>();

        for (AllotmentCandidate candidate : candidates) {

            Long applicationId =
                    candidate.meritCandidate().applicationId();

            if (!institutionApplicationIds.contains(applicationId)) {
                throw new GeneralException(
                        "404:Application not found");
            }

            if (candidateById.putIfAbsent(
                    applicationId, candidate) != null) {

                throw new GeneralException(
                        "400:Duplicate allotment candidate");
            }
        }

        List<SeatMatrix> seatRows =
                seatMatrixRepo.findForRound(roundId, institutionId);

        if (seatRows.isEmpty()) {
            throw new GeneralException(
                    "409:Seat matrix has not been configured");
        }

        Map<Long, Map<String, Integer>> vacantSeats =
                new HashMap<>();

        for (SeatMatrix seat : seatRows) {

            if ("TFWS".equals(seat.getCategory())
                    && seat.getVacantSeats() > 0) {
                throw new GeneralException(
                        "409:TFWS allocation priority requires confirmation");
            }

            vacantSeats
                    .computeIfAbsent(
                            seat.getBranchId(),
                            key -> new HashMap<>())
                    .put(seat.getCategory(), seat.getVacantSeats());
        }

        List<AllotmentDecision> decisions;

        try {
            decisions = allotmentService.run(
                    candidates, vacantSeats);
        } catch (IllegalArgumentException exception) {
            throw new GeneralException(
                    "409:Allotment cannot run with unresolved or invalid merit data");
        }

        List<MeritRecord> meritRecords = new ArrayList<>();
        List<AllotmentRecord> allotmentRecords = new ArrayList<>();

        for (AllotmentDecision decision : decisions) {

            AllotmentCandidate candidate =
                    candidateById.get(decision.applicationId());

            meritRecords.add(new MeritRecord(
                    roundId,
                    decision.applicationId(),
                    decision.rank(),
                    candidate.meritCandidate().cetPercentile()));

            if (decision.seatChoice().isPresent()) {

                var choice = decision.seatChoice().orElseThrow();

                allotmentRecords.add(new AllotmentRecord(
                        roundId,
                        decision.applicationId(),
                        choice.branchId(),
                        choice.category(),
                        "Highest available eligible branch preference"));

                Map<String, Integer> branchSeats =
                        vacantSeats.get(choice.branchId());

                branchSeats.compute(
                        choice.category(),
                        (category, count) -> count - 1);
            }
        }

        for (SeatMatrix seat : seatRows) {

            seat.updateVacantSeats(
                    vacantSeats
                            .get(seat.getBranchId())
                            .get(seat.getCategory()));
        }

        meritRecordRepo.saveAll(meritRecords);
        allotmentRecordRepo.saveAll(allotmentRecords);
        seatMatrixRepo.saveAll(seatRows);

        round.markProvisional();
        roundRepo.save(round);

        meritRecordRepo.flush();

        return meritRecordRepo.findResultsForInstitution(
                roundId, institutionId);
    }
}