package com.admitflow.unit;

import com.admitflow.Institute.Repo.InstitutionRepo;
import com.admitflow.Redis.Service.CacheService;
import com.admitflow.Security.Auth.AuthErrors.AuthorizationFailureException;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceRefreshTest {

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
                encoder, authManager, institutionRepo, Duration.ofDays(7), Duration.ofMinutes(15)
        );
    }

    @Test
    void refresh_resolvesByUidAndRotatesHashInRedis() throws Exception {
        String rawToken = "rt-1";
        Users user = new Users(1L, "qa.student@example.com", "hash", Role.APPLICANT);
        user.setUserId(2L);

        when(rtService.isTokenExpired(rawToken)).thenReturn(false);
        when(rtService.extractUserName(rawToken)).thenReturn("qa.student@example.com");
        when(rtService.extractUserId(rawToken)).thenReturn(2L);
        when(rtService.extractInstitutionId(rawToken)).thenReturn(1L);
        when(userRepo.findById(2L)).thenReturn(Optional.of(user));
        when(encoder.encodeSha256(rawToken)).thenReturn("sha-1");
        when(cacheService.get("rt:user:2", String.class)).thenReturn(Optional.of("sha-1"));
        when(jwtService.generateToken("qa.student@example.com", 2L, 1L)).thenReturn("at-2");
        when(rtService.generateToken("qa.student@example.com", 2L, 1L)).thenReturn("rt-2");
        when(encoder.encodeSha256("rt-2")).thenReturn("sha-2");

        TokenDTO dto = userService.refresh(rawToken);

        assertEquals("at-2", dto.accessToken());
        assertEquals(1L, dto.institutionId());
        verify(cacheService).put(eq("rt:user:2"), eq("sha-2"), eq(Duration.ofDays(7)));
    }

    @Test
    void refresh_revokesSessionOnHashMismatch() {
        String rawToken = "rt-stale";
        Users user = new Users(1L, "qa.student@example.com", "hash", Role.APPLICANT);
        user.setUserId(2L);

        when(rtService.isTokenExpired(rawToken)).thenReturn(false);
        when(rtService.extractUserName(rawToken)).thenReturn("qa.student@example.com");
        when(rtService.extractUserId(rawToken)).thenReturn(2L);
        when(rtService.extractInstitutionId(rawToken)).thenReturn(1L);
        when(userRepo.findById(2L)).thenReturn(Optional.of(user));
        when(encoder.encodeSha256(rawToken)).thenReturn("sha-stale");
        when(cacheService.get("rt:user:2", String.class)).thenReturn(Optional.of("sha-current"));

        assertThrows(AuthorizationFailureException.class, () -> userService.refresh(rawToken));
        verify(cacheService).evict("rt:user:2");
    }

    @Test
    void refresh_rejectsTenantClaimMismatch() {
        String rawToken = "rt-wrong-tid";
        Users user = new Users(1L, "qa.student@example.com", "hash", Role.APPLICANT);
        user.setUserId(2L);

        when(rtService.isTokenExpired(rawToken)).thenReturn(false);
        when(rtService.extractUserName(rawToken)).thenReturn("qa.student@example.com");
        when(rtService.extractUserId(rawToken)).thenReturn(2L);
        when(rtService.extractInstitutionId(rawToken)).thenReturn(99L);
        when(userRepo.findById(2L)).thenReturn(Optional.of(user));

        assertThrows(AuthorizationFailureException.class, () -> userService.refresh(rawToken));
        verify(cacheService, never()).put(anyString(), any(), any());
    }
}