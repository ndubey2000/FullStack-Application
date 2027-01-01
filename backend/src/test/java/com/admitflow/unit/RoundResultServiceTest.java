package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.MeritRecordRepo;
import com.admitflow.Allotment.Service.RoundResultService;
import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RoundResultServiceTest {

    private final AllotmentRoundRepo roundRepo =
            mock(AllotmentRoundRepo.class);

    private final MeritRecordRepo meritRepo =
            mock(MeritRecordRepo.class);

    private final ApplicantRepo applicantRepo =
            mock(ApplicantRepo.class);

    private final RoundResultService service =
            new RoundResultService(
                    roundRepo, meritRepo, applicantRepo);

    @Test
    void getResults_hidesProvisionalResultsFromApplicant() {

        prepareRound("PROVISIONAL");

        var exception = assertThrows(
                GeneralException.class,
                () -> service.getResults(
                        5L, actor(Role.APPLICANT, 1L)));

        assertEquals(
                "404:Allotment results not found",
                exception.getMessage());

        verifyNoInteractions(meritRepo, applicantRepo);
    }

    @Test
    void getResults_returnsOwnResultAfterApproval()
            throws GeneralException {

        prepareRound("APPROVED");

        Applicant applicant = mock(Applicant.class);

        when(applicant.getApplicantId()).thenReturn(20L);

        when(applicantRepo.findByInstitutionIdAndEmail(
                1L, "applicant@example.com"))
                .thenReturn(Optional.of(applicant));

        var expected = new RoundResultResponse(
                100L,
                "APP000100",
                1,
                new BigDecimal("96"),
                1L,
                "OPEN",
                "ALLOTTED",
                "Seat available");

        when(meritRepo.findResultsForApplicant(5L, 1L, 20L))
                .thenReturn(List.of(expected));

        assertEquals(
                List.of(expected),
                service.getResults(
                        5L, actor(Role.APPLICANT, 1L)));

        verify(meritRepo).findResultsForApplicant(5L, 1L, 20L);
    }

    @Test
    void getResults_allowsPrincipalToViewProvisionalResults()
            throws GeneralException {

        prepareRound("PROVISIONAL");

        when(meritRepo.findResultsForInstitution(5L, 1L))
                .thenReturn(List.of());

        service.getResults(
                5L, actor(Role.PRINCIPAL, 1L));

        verify(meritRepo).findResultsForInstitution(5L, 1L);

        verifyNoInteractions(applicantRepo);
    }

    @Test
    void getResults_hidesAnotherInstitutionsRound() {

        when(roundRepo.findByRoundIdAndInstitutionId(5L, 2L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                GeneralException.class,
                () -> service.getResults(
                        5L, actor(Role.APPLICANT, 2L)));

        assertEquals(
                "404:Allotment round not found",
                exception.getMessage());

        verifyNoInteractions(meritRepo, applicantRepo);
    }

    @Test
    void getResults_refusesUnauthorizedRole() {

        var exception = assertThrows(
                GeneralException.class,
                () -> service.getResults(
                        5L, actor(Role.ACCOUNTS, 1L)));

        assertEquals(
                "403:You cannot view allotment results",
                exception.getMessage());

        verifyNoInteractions(
                roundRepo, meritRepo, applicantRepo);
    }

    private void prepareRound(String status) {

        AllotmentRound round = mock(AllotmentRound.class);

        when(round.getStatus()).thenReturn(status);

        when(roundRepo.findByRoundIdAndInstitutionId(5L, 1L))
                .thenReturn(Optional.of(round));
    }

    private UserData actor(Role role, Long institutionId) {

        UserData actor = mock(UserData.class);

        when(actor.getUserId()).thenReturn(10L);
        when(actor.getRole()).thenReturn(role);
        when(actor.getInstitutionId()).thenReturn(institutionId);
        when(actor.getUsername()).thenReturn("applicant@example.com");

        return actor;
    }
}