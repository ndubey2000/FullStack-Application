package com.admitflow.Allotment.Service;

import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.MeritRecordRepo;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RoundResultService {

    private static final Set<Role> STAFF_ROLES = Set.of(
            Role.PRINCIPAL,
            Role.ADMIN_STAFF,
            Role.OFFICE_STAFF,
            Role.ADMISSIONS_IN_CHARGE);

    private final AllotmentRoundRepo roundRepo;
    private final MeritRecordRepo meritRepo;
    private final ApplicantRepo applicantRepo;

    public RoundResultService(
            AllotmentRoundRepo roundRepo,
            MeritRecordRepo meritRepo,
            ApplicantRepo applicantRepo) {

        this.roundRepo = roundRepo;
        this.meritRepo = meritRepo;
        this.applicantRepo = applicantRepo;
    }

    public List<RoundResultResponse> getResults(
            Long roundId,
            UserData actor) throws GeneralException {

        if (actor == null || actor.getUserId() == null) {
            throw new GeneralException("401:Authentication required");
        }

        Role role = actor.getRole();

        if (role == null
                || (role != Role.APPLICANT && !STAFF_ROLES.contains(role))) {

            throw new GeneralException(
                    "403:You cannot view allotment results");
        }

        Long institutionId = actor.getInstitutionId();

        if (institutionId == null) {
            throw new GeneralException("404:Allotment round not found");
        }

        AllotmentRound round =
                roundRepo.findByRoundIdAndInstitutionId(
                        roundId, institutionId)
                        .orElseThrow(() -> new GeneralException(
                                "404:Allotment round not found"));

        if (role == Role.APPLICANT) {

            if (!"APPROVED".equals(round.getStatus())) {
                throw new GeneralException(
                        "404:Allotment results not found");
            }

            return applicantRepo.findByInstitutionIdAndEmail(
                            institutionId, actor.getUsername())
                    .map(applicant ->
                            meritRepo.findResultsForApplicant(
                                    roundId,
                                    institutionId,
                                    applicant.getApplicantId()))
                    .orElseGet(List::of);
        }

        if (!"PROVISIONAL".equals(round.getStatus())
                && !"APPROVED".equals(round.getStatus())) {

            return List.of();
        }

        return meritRepo.findResultsForInstitution(
                roundId, institutionId);
    }
}