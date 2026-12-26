package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.admitflow.Application.DTO.SubmitApplicationRequest;
import com.admitflow.Application.Entity.Applicant;
import com.admitflow.Application.Entity.Application;
import com.admitflow.Application.Repo.ApplicantRepo;
import com.admitflow.Application.Repo.ApplicationRepo;
import com.admitflow.Application.Service.ApplicationService;
import com.admitflow.Exception.GeneralException;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ApplicationServiceTest {

    private static final LocalDate DOB = LocalDate.of(2008, 6, 28);

    private ApplicantRepo applicantRepo;
    private ApplicationRepo applicationRepo;
    private ApplicationService service;

    @BeforeEach
    void setUp() {
        applicantRepo = mock(ApplicantRepo.class);
        applicationRepo = mock(ApplicationRepo.class);
        service = new ApplicationService(applicantRepo, applicationRepo);
    }

    @Test
    void submit_savesApplicationAsSubmitted() throws GeneralException {
        when(applicantRepo.save(any())).thenAnswer(call -> {
            Applicant saved = mock(Applicant.class);
            when(saved.getApplicantId()).thenReturn(5L);
            return saved;
        });
        when(applicationRepo.save(any())).thenAnswer(call -> call.getArgument(0));

        var saved = service.submit(request("riya@example.com"), user("riya@example.com", Role.APPLICANT));

        assertEquals("APP000005", saved.applicationNo());
        assertEquals("SUBMITTED", saved.status());
    }

    @Test
    void submit_refusesSomeoneElsesEmail() {
        assertRefused("400:", request("other@example.com"));
    }

    @Test
    void submit_refusesSecondApplication() {
        when(applicantRepo.existsByInstitutionIdAndEmail(1L, "riya@example.com")).thenReturn(true);
        assertRefused("409:You have already", request("riya@example.com"));
    }

    @Test
    void submit_refusesDuplicateMobile() {
        when(applicantRepo.existsByInstitutionIdAndMobile(1L, "9876543210")).thenReturn(true);
        assertRefused("409:This mobile", request("riya@example.com"));
    }

    @Test
    void submit_refusesDuplicateCetRollNo() {
        when(applicantRepo.existsByInstitutionIdAndCetRollNo(1L, "TEST001")).thenReturn(true);
        assertRefused("409:This CET", request("riya@example.com"));
    }

    @Test
    void findById_hidesAnotherApplicantsApplication() {
        when(applicationRepo.findByApplicationIdAndInstitutionId(10L, 1L))
                .thenReturn(Optional.of(new Application(1L, 5L, "APP000005", "OPEN")));
        when(applicantRepo.findById(5L)).thenReturn(Optional.of(
                new Applicant(1L, "Riya Test", DOB, "9876543210", "riya@example.com", "TEST001")));

        GeneralException error = assertThrows(GeneralException.class,
                () -> service.findById(10L, user("someone.else@example.com", Role.APPLICANT)));

        assertTrue(error.getMessage().startsWith("404:"));
    }

    private void assertRefused(String expected, SubmitApplicationRequest request) {
        GeneralException error = assertThrows(GeneralException.class,
                () -> service.submit(request, user("riya@example.com", Role.APPLICANT)));

        assertTrue(error.getMessage().startsWith(expected));
        verify(applicantRepo, never()).save(any());
    }

    private SubmitApplicationRequest request(String email) {
        return new SubmitApplicationRequest("Riya Test", DOB, "9876543210", email, "test001", "OPEN");
    }

    private UserData user(String email, Role role) {
        return new UserData(new Users(1L, email, "hash", role));
    }
}