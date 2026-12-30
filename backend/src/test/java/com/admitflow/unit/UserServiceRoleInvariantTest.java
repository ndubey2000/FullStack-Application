package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.util.ReflectionTestUtils;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Redis.Service.CacheService;
import com.admitflow.Security.Auth.DTO.ChangeRoleRequest;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import com.admitflow.Security.Auth.Repo.UserRepo;
import com.admitflow.Security.Auth.Service.JWTService;
import com.admitflow.Security.Auth.Service.RefreshTokenService;
import com.admitflow.Security.Auth.Service.UserService;
import com.admitflow.Security.Cryptography.CryptoService;

@ExtendWith(MockitoExtension.class)
public class UserServiceRoleInvariantTest {

    @Mock private UserRepo userRepo;
    @Mock private CacheService cacheService;
    @Mock private RefreshTokenService rtService;
    @Mock private JWTService jwtService;
    @Mock private CryptoService encoder;
    @Mock private AuthenticationManager authManager;
    @Mock private InstitutionRepo institutionRepo;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepo,
                cacheService,
                rtService,
                jwtService,
                encoder,
                authManager,
                institutionRepo,
                Duration.ofDays(7),Duration.ofMinutes(15));
    }

    @Test
    void changeRole_rejectsSuperAdminWhenCapReached() {
        String targetEmail = "staff@admitflow.com";
        Users target = mock(Users.class);
        when(target.getRole()).thenReturn(Role.STAFF_USER);
        when(target.getEmail()).thenReturn(targetEmail);
        when(userRepo.findAllByEmailIgnoreCase(targetEmail)).thenReturn(List.of(target));
        when(userRepo.countByRole(Role.SUPER_ADMIN)).thenReturn(3);

        Users superUser = new Users(null, "admin@admitflow.com", "akjsdhkjshdnahsudhn", Role.SUPER_ADMIN);
        ReflectionTestUtils.setField(superUser, "userId", 1L);
        UserData superActor = new UserData(superUser);

        ChangeRoleRequest request = new ChangeRoleRequest(targetEmail, Role.SUPER_ADMIN);

        GeneralException ex = assertThrows(
                GeneralException.class,
                () -> userService.changeRole(request, superActor));

        assertTrue(ex.getMessage().startsWith("409:"));
        verify(userRepo, never()).updateRoleById(anyLong(), any());
        verify(userRepo, never()).findById(anyLong());
    }
}