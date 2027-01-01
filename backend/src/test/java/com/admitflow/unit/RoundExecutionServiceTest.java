package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.admitflow.AdmissionRules.DTO.MeritCandidate;
import com.admitflow.AdmissionRules.Service.MeritService;
import com.admitflow.AdmissionRules.Service.SeatAllocationService;
import com.admitflow.Allotment.DTO.AllotmentCandidate;
import com.admitflow.Allotment.DTO.RoundResultResponse;
import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Entity.SeatMatrix;
import com.admitflow.Allotment.Repo.AllotmentRecordRepo;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.MeritRecordRepo;
import com.admitflow.Allotment.Repo.SeatMatrixRepo;
import com.admitflow.Allotment.Service.AllotmentService;
import com.admitflow.Allotment.Service.RoundExecutionService;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoundExecutionServiceTest {

    private final AllotmentRoundRepo roundRepo =
            mock(AllotmentRoundRepo.class);

    private final SeatMatrixRepo seatMatrixRepo =
            mock(SeatMatrixRepo.class);

    private final MeritRecordRepo meritRecordRepo =
            mock(MeritRecordRepo.class);

    private final AllotmentRecordRepo allotmentRecordRepo =
            mock(AllotmentRecordRepo.class);

    private final ApplicationRepo applicationRepo =
            mock(ApplicationRepo.class);

    private final UserData actor = mock(UserData.class);

    private final AllotmentService allotmentService =
            new AllotmentService(
                    new MeritService(),
                    new SeatAllocationService());

    private final RoundExecutionService service =
            new RoundExecutionService(
                    roundRepo,
                    seatMatrixRepo,
                    meritRecordRepo,
                    allotmentRecordRepo,
                    applicationRepo,
                    allotmentService);

    @BeforeEach
    void setUp() {
        when(actor.getUserId()).thenReturn(10L);
        when(actor.getInstitutionId()).thenReturn(1L);
        when(actor.getRole()).thenReturn(Role.ADMIN_STAFF);
    }

    @Test
    void runPrepared_savesResultsAndUpdatesVacantSeats()
            throws GeneralException {

        AllotmentRound round = new AllotmentRound(1L);

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(
                1L, 1L)).thenReturn(Optional.of(round));

        Application application = mock(Application.class);

        when(application.getApplicationId()).thenReturn(1L);

        when(applicationRepo
                .findByInstitutionIdOrderByApplicationIdDesc(1L))
                .thenReturn(List.of(application));

        SeatMatrix seat = mock(SeatMatrix.class);

        when(seat.getBranchId()).thenReturn(1L);
        when(seat.getCategory()).thenReturn("OPEN");
        when(seat.getVacantSeats()).thenReturn(1);

        when(seatMatrixRepo.findForRound(1L, 1L))
                .thenReturn(List.of(seat));

        AllotmentCandidate candidate = new AllotmentCandidate(
                new MeritCandidate(
                        1L,
                        new BigDecimal("91.32"),
                        new BigDecimal("90"),
                        new BigDecimal("85"),
                        LocalDate.parse("2008-03-03")),
                "OPEN",
                Set.of("OPEN"),
                List.of(1L));

        service.runPrepared(1L, actor, List.of(candidate));

        verify(meritRecordRepo).saveAll(anyList());
        verify(allotmentRecordRepo).saveAll(anyList());
        verify(seat).updateVacantSeats(0);
        verify(seatMatrixRepo).saveAll(List.of(seat));
        verify(roundRepo).save(round);

        assertEquals("PROVISIONAL", round.getStatus());
    }

    @Test
    void runPrepared_returnsExistingProvisionalResults()
            throws GeneralException {

        AllotmentRound round = new AllotmentRound(1L);
        round.markProvisional();

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(
                1L, 1L)).thenReturn(Optional.of(round));

        List<RoundResultResponse> existingResults = List.of(
                new RoundResultResponse(
                        1L,
                        "APP000001",
                        1,
                        new BigDecimal("91.32"),
                        1L,
                        "OPEN",
                        "ALLOTTED",
                        "Highest available eligible branch preference"));

        when(meritRecordRepo.findResultsForInstitution(1L, 1L))
                .thenReturn(existingResults);

        assertEquals(
                existingResults,
                service.runPrepared(1L, actor, List.of()));

        verifyNoInteractions(
                seatMatrixRepo,
                allotmentRecordRepo,
                applicationRepo);
    }

    @Test
    void runPrepared_preservesApprovedRound()
            throws GeneralException {

        AllotmentRound round = new AllotmentRound(1L);

        round.markProvisional();
        round.markApproved(20L);

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(
                1L, 1L)).thenReturn(Optional.of(round));

        when(meritRecordRepo.findResultsForInstitution(1L, 1L))
                .thenReturn(List.of());

        service.runPrepared(1L, actor, List.of());

        assertEquals("APPROVED", round.getStatus());

        verifyNoInteractions(
                seatMatrixRepo,
                allotmentRecordRepo,
                applicationRepo);
    }

    @Test
    void runPrepared_refusesApplicant() {

        when(actor.getRole()).thenReturn(Role.APPLICANT);

        GeneralException exception = assertThrows(
                GeneralException.class,
                () -> service.runPrepared(
                        1L, actor, List.of()));

        assertEquals(
                "403:You cannot execute allotment rounds",
                exception.getMessage());

        verifyNoInteractions(roundRepo);
    }

    @Test
    void runPrepared_hidesAnotherInstitutionsRound() {

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(
                99L, 1L)).thenReturn(Optional.empty());

        GeneralException exception = assertThrows(
                GeneralException.class,
                () -> service.runPrepared(
                        99L, actor, List.of()));

        assertEquals(
                "404:Round not found",
                exception.getMessage());

        verifyNoInteractions(
                seatMatrixRepo,
                meritRecordRepo,
                allotmentRecordRepo);
    }
}