package com.admitflow.Allotment.Service;

import com.admitflow.Allotment.DTO.RoundApprovalResponse;
import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Entity.RoundApprovalEvent;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.RoundApprovalEventRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoundApprovalService {

    private final AllotmentRoundRepo roundRepo;
    private final RoundApprovalEventRepo auditRepo;

    public RoundApprovalService(
            AllotmentRoundRepo roundRepo,
            RoundApprovalEventRepo auditRepo) {

        this.roundRepo = roundRepo;
        this.auditRepo = auditRepo;
    }

    @Transactional(rollbackFor = GeneralException.class)
    public RoundApprovalResponse approve(
            Long roundId,
            UserData actor) throws GeneralException {

        if (actor == null || actor.getUserId() == null) {
            throw new GeneralException("401:Authentication required");
        }

        if (actor.getRole() != Role.PRINCIPAL) {
            throw new GeneralException(
                    "403:Only the Principal can approve an allotment round");
        }

        Long institutionId = actor.getInstitutionId();

        if (institutionId == null) {
            throw new GeneralException("404:Allotment round not found");
        }

        AllotmentRound round =
                roundRepo.findByRoundIdAndInstitutionIdForUpdate(
                        roundId, institutionId)
                        .orElseThrow(() -> new GeneralException(
                                "404:Allotment round not found"));

        if (!"PROVISIONAL".equals(round.getStatus())) {
            throw new GeneralException(
                    "409:Only provisional rounds can be approved");
        }

        Long approverId = actor.getUserId();

        OffsetDateTime approvedAt =
                OffsetDateTime.now(ZoneOffset.UTC);

        round.markApproved(approverId);

        roundRepo.save(round);

        auditRepo.save(new RoundApprovalEvent(
                institutionId,
                approverId,
                roundId,
                approvedAt));

        return new RoundApprovalResponse(
                roundId,
                "APPROVED",
                approverId,
                approvedAt);
    }
}