package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.util.ReflectionTestUtils;

import com.admitflow.Institute.Entity.Institution;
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

@ExtendWith(MockitoExtension.class)
public class UserServiceLoginDisambiguationTest {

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
                Duration.ofDays(7),
                Duration.ofMinutes(15)
            );
    }

    @Test
    void login_singleMatch_issuesBearerTokensImmediately() throws Exception {
        Users user = new Users(10L, "student@example.com", "hash1", Role.APPLICANT);
        ReflectionTestUtils.setField(user, "userId", 101L);

        when(userRepo.findAllByEmailIgnoreCase("student@example.com")).thenReturn(List.of(user));
        when(encoder.matchesBcrypt("Secret@123", "hash1")).thenReturn(true);
        when(jwtService.generateToken("student@example.com", 101L, 10L)).thenReturn("access-jwt");
        when(rtService.generateToken("student@example.com", 101L, 10L)).thenReturn("refresh-jwt");
        when(encoder.encodeSha256("refresh-jwt")).thenReturn("refresh-sha");

        TokenDTO result = userService.login(new SignInDTO("STUDENT@example.com", "Secret@123"));

        assertFalse(result.institutionSelectionRequired());
        assertEquals("access-jwt", result.accessToken());
        assertEquals("refresh-jwt", result.refreshToken());
        assertEquals(Role.APPLICANT, result.role());
        assertEquals(10L, result.institutionId());
        verify(cacheService, never()).put(startsWith("auth:login-challenge:"), any(), any());
    }

    @Test
    void login_multipleMatches_returnsChallengeWithoutTokens() throws Exception {
        Users u1 = new Users(10L, "student@example.com", "hash1", Role.APPLICANT);
        Users u2 = new Users(20L, "student@example.com", "hash2", Role.APPLICANT);
        ReflectionTestUtils.setField(u1, "userId", 101L);
        ReflectionTestUtils.setField(u2, "userId", 202L);

        Institution inst1 = mock(Institution.class);
        when(inst1.getInstitutionId()).thenReturn(10L);
        when(inst1.getCode()).thenReturn("INST10");
        when(inst1.getName()).thenReturn("Vidyanidhi Engg");

        Institution inst2 = mock(Institution.class);
        when(inst2.getInstitutionId()).thenReturn(20L);
        when(inst2.getCode()).thenReturn("INST20");
        when(inst2.getName()).thenReturn("Kalinga Tech");

        when(userRepo.findAllByEmailIgnoreCase("student@example.com")).thenReturn(List.of(u1, u2));
        when(encoder.matchesBcrypt("Secret@123", "hash1")).thenReturn(true);
        when(encoder.matchesBcrypt("Secret@123", "hash2")).thenReturn(true);
        when(institutionRepo.findAllById(List.of(10L, 20L))).thenReturn(List.of(inst1, inst2));

        TokenDTO result = userService.login(new SignInDTO("student@example.com", "Secret@123"));

        assertTrue(result.institutionSelectionRequired());
        assertNotNull(result.challengeToken());
        assertNull(result.accessToken());
        assertNull(result.refreshToken());
        assertEquals(2, result.institutions().size());
        verify(cacheService).put(
                eq("auth:login-challenge:" + result.challengeToken()),
                eq(List.of(101L, 202L)),
                eq(Duration.ofMinutes(5)));
    }

    @Test
    void selectInstitution_consumesChallengeOnceAndIssuesTokens() throws Exception {
        Users u1 = new Users(10L, "student@example.com", "hash1", Role.APPLICANT);
        Users u2 = new Users(20L, "student@example.com", "hash2", Role.APPLICANT);
        ReflectionTestUtils.setField(u1, "userId", 101L);
        ReflectionTestUtils.setField(u2, "userId", 202L);

        String key = "auth:login-challenge:chal-123";
        when(cacheService.getAndDelete(key, List.class)).thenReturn(Optional.of(List.of(101L, 202L)));
        when(userRepo.findAllById(List.of(101L, 202L))).thenReturn(List.of(u1, u2));
        when(jwtService.generateToken("student@example.com", 202L, 20L)).thenReturn("access-20");
        when(rtService.generateToken("student@example.com", 202L, 20L)).thenReturn("refresh-20");
        when(encoder.encodeSha256("refresh-20")).thenReturn("sha-20");

        TokenDTO result = userService.selectInstitution(new SelectInstitutionLoginRequest("chal-123", 20L));

        assertFalse(result.institutionSelectionRequired());
        assertEquals("access-20", result.accessToken());
        assertEquals(20L, result.institutionId());
        verify(cacheService).getAndDelete(key, List.class);
    }

    @Test
    void selectInstitution_expiredOrReusedChallenge_throws() {
        when(cacheService.getAndDelete("auth:login-challenge:expired", List.class))
                .thenReturn(Optional.empty());

        assertThrows(
                AuthorizationFailureException.class,
                () -> userService.selectInstitution(new SelectInstitutionLoginRequest("expired", 10L)));
    }
}