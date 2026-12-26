package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.util.ReflectionTestUtils;

import com.admitflow.Exception.GeneralException;
import com.admitflow.Redis.Service.CacheService;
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

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepo, cacheService, rtService, jwtService, encoder, authManager, Duration.ofDays(7));
    }

    @Test
    void changeRole_rejectsSecondSuperAdmin() {
        Users target = mock(Users.class);
        when(target.getRole()).thenReturn(Role.STAFF_USER);
        when(userRepo.findById(2L)).thenReturn(Optional.of(target));
        when(userRepo.countByRole(Role.SUPER_ADMIN)).thenReturn(1);

        Users superUser = new Users(null, "admin@admitflow.com", "akjsdhkjshdnahsudhn", Role.SUPER_ADMIN);
        ReflectionTestUtils.setField(superUser, "userId", 1L);
        UserData superActor = new UserData(superUser);

        GeneralException ex = assertThrows(
                GeneralException.class,
                () -> userService.changeRole(2L, Role.SUPER_ADMIN, superActor));

        assertTrue(ex.getMessage().startsWith("409:"));
        verify(userRepo, never()).updateRoleById(anyLong(), any());
    }
}