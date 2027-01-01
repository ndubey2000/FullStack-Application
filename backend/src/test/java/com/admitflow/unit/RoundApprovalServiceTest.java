package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.admitflow.Allotment.Entity.AllotmentRound;
import com.admitflow.Allotment.Entity.RoundApprovalEvent;
import com.admitflow.Allotment.Repo.AllotmentRoundRepo;
import com.admitflow.Allotment.Repo.RoundApprovalEventRepo;
import com.admitflow.Allotment.Service.RoundApprovalService;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Model.UserData;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoundApprovalServiceTest {

    private final AllotmentRoundRepo roundRepo =
            mock(AllotmentRoundRepo.class);

    private final RoundApprovalEventRepo auditRepo =
            mock(RoundApprovalEventRepo.class);

    private final RoundApprovalService service =
            new RoundApprovalService(roundRepo, auditRepo);

    @Test
    void approve_allowsPrincipalAndRecordsApproval()
            throws GeneralException {

        UserData actor = actor(Role.PRINCIPAL, 1L);

        AllotmentRound round = mock(AllotmentRound.class);

        when(round.getStatus()).thenReturn("PROVISIONAL");

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(5L, 1L))
                .thenReturn(Optional.of(round));

        var response = service.approve(5L, actor);

        assertEquals(5L, response.roundId());
        assertEquals("APPROVED", response.status());
        assertEquals(10L, response.approvedBy());
        assertNotNull(response.approvedAt());

        verify(round).markApproved(10L);
        verify(roundRepo).save(round);

        var captor = ArgumentCaptor.forClass(RoundApprovalEvent.class);

        verify(auditRepo).save(captor.capture());

        var event = captor.getValue();

        assertEquals(1L, event.getInstitutionId());
        assertEquals(10L, event.getActorId());
        assertEquals(5L, event.getEntityId());
        assertEquals("ROUND_APPROVED", event.getAction());
        assertEquals(response.approvedAt(), event.getCreatedAt());
    }

    @Test
    void approve_refusesApplicant() {

        var exception = assertThrows(
                GeneralException.class,
                () -> service.approve(
                        5L, actor(Role.APPLICANT, 1L)));

        assertEquals(
                "403:Only the Principal can approve an allotment round",
                exception.getMessage());

        verifyNoInteractions(roundRepo, auditRepo);
    }

    @Test
    void approve_refusesOfficeStaff() {

        var exception = assertThrows(
                GeneralException.class,
                () -> service.approve(
                        5L, actor(Role.OFFICE_STAFF, 1L)));

        assertEquals(
                "403:Only the Principal can approve an allotment round",
                exception.getMessage());

        verifyNoInteractions(roundRepo, auditRepo);
    }

    @Test
    void approve_hidesRoundFromAnotherInstitution() {

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(5L, 2L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                GeneralException.class,
                () -> service.approve(
                        5L, actor(Role.PRINCIPAL, 2L)));

        assertEquals(
                "404:Allotment round not found",
                exception.getMessage());

        verifyNoInteractions(auditRepo);
    }

    @Test
    void approve_refusesDraftRound() {

        AllotmentRound round = mock(AllotmentRound.class);

        when(round.getStatus()).thenReturn("DRAFT");

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(5L, 1L))
                .thenReturn(Optional.of(round));

        var exception = assertThrows(
                GeneralException.class,
                () -> service.approve(
                        5L, actor(Role.PRINCIPAL, 1L)));

        assertEquals(
                "409:Only provisional rounds can be approved",
                exception.getMessage());

        verifyNoInteractions(auditRepo);
    }

    @Test
    void approve_refusesAlreadyApprovedRound() {

        AllotmentRound round = mock(AllotmentRound.class);

        when(round.getStatus()).thenReturn("APPROVED");

        when(roundRepo.findByRoundIdAndInstitutionIdForUpdate(5L, 1L))
                .thenReturn(Optional.of(round));

        var exception = assertThrows(
                GeneralException.class,
                () -> service.approve(
                        5L, actor(Role.PRINCIPAL, 1L)));

        assertEquals(
                "409:Only provisional rounds can be approved",
                exception.getMessage());

        verifyNoInteractions(auditRepo);
    }

    private UserData actor(Role role, Long institutionId) {

        UserData actor = mock(UserData.class);

        when(actor.getUserId()).thenReturn(10L);
        when(actor.getRole()).thenReturn(role);
        when(actor.getInstitutionId()).thenReturn(institutionId);

        return actor;
    }
}