package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Institute.Service.InstitutionService;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;

@ExtendWith(MockitoExtension.class)
class InstitutionServiceTest {

    @Mock
    private InstitutionRepo institutionRepo;

    @InjectMocks
    private InstitutionService institutionService;

    @Test
    void update_rejectsCrossTenantAdminStaff_withOpaque404_evenForLargeIds() {
        Long instA = 10_000L; // outside Integer cache (-128..127)
        Long instB = 10_001L;

        UserData staffA = new UserData(
                new Users(instA, "staff@edu.abc", "HJakjbjYTHVDSpJHGWMNBDBdJHAGDMNbdhb", Role.ADMIN_STAFF));

        GeneralException ex = assertThrows(
                GeneralException.class,
                () -> institutionService.update(instB, null, "New Name", null, staffA));

        assertTrue(ex.getMessage().startsWith("404:"));
        verify(institutionRepo, never()).findById(any());
        verify(institutionRepo, never()).save(any());
    }
}