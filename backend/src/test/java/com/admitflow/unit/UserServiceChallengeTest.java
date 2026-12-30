package com.admitflow.unit;

import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Redis.Service.CacheService;
import com.admitflow.Security.Auth.AuthErrors.AuthorizationFailureException;
import com.admitflow.Security.Auth.DTO.SelectInstitutionLoginRequest;
import com.admitflow.Security.Auth.DTO.SignInDTO;
import com.admitflow.Security.Auth.DTO.TokenDTO;
import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Repo.UserRepo;
import com.admitflow.Security.Auth.Service.JWTService;
import com.admitflow.Security.Auth.Service.RefreshTokenService;
import com.admitflow.Security.Auth.Service.UserService;
import com.admitflow.Security.Cryptography.CryptoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceChallengeTest {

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
                userRepo, cacheService, rtService, jwtService,
                encoder, authManager, institutionRepo, Duration.ofDays(7),Duration.ofMinutes(15)
        );
    }

    @Test
    void login_returnsChallengeWhenEmailExistsInMultipleInstitutions() throws Exception {
        Users u1 = new Users(1L, "qa.student@example.com", "h1", Role.APPLICANT);
        u1.setUserId(10L);
        Users u2 = new Users(2L, "qa.student@example.com", "h2", Role.APPLICANT);
        u2.setUserId(11L);

        when(userRepo.findAllByEmailIgnoreCase("qa.student@example.com")).thenReturn(List.of(u1, u2));
        when(encoder.matchesBcrypt("Pass@1234", "h1")).thenReturn(true);
        when(encoder.matchesBcrypt("Pass@1234", "h2")).thenReturn(true);
        when(institutionRepo.findAllById(List.of(1L, 2L))).thenReturn(List.of());

        TokenDTO dto = userService.login(new SignInDTO("qa.student@example.com", "Pass@1234"));

        assertTrue(dto.institutionSelectionRequired());
        assertNotNull(dto.challengeToken());
        assertNull(dto.accessToken());
        verify(cacheService, never()).put(startsWith("rt:user:"), any(), any());
    }

    @Test
    void selectInstitution_rejectsExpiredOrReplayedChallenge() {
        when(cacheService.getAndDelete(eq("auth:login-challenge:used-id"), eq(List.class)))
                .thenReturn(Optional.empty());

        assertThrows(
                AuthorizationFailureException.class,
                () -> userService.selectInstitution(new SelectInstitutionLoginRequest("used-id", 1L))
        );
    }
}
