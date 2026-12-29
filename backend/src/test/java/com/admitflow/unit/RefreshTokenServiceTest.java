package com.admitflow.unit;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.admitflow.Security.Auth.Service.RefreshTokenService;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

public class RefreshTokenServiceTest {

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService();
        String secret = Base64.getEncoder().encodeToString(
                "admitflow-test-refresh-secret-key-must-be-256-bits-long!".getBytes()
        );
        ReflectionTestUtils.setField(service, "secretKey", secret);
        ReflectionTestUtils.setField(service, "refreshTokenLife", 604_800_000L);
    }

    @Test
    void generateToken_embedsUidTidAndJtiClaims() {
        String token = service.generateToken("qa.student@example.com", 42L, 7L);

        assertEquals("qa.student@example.com", service.extractUserName(token));
        assertEquals(42L, service.extractUserId(token));
        assertEquals(7L, service.extractInstitutionId(token));
        Claims claims = service.extractAllClaims(token);
        assertNotNull(claims.get("jti"));
        assertFalse(service.isTokenExpired(token));
    }

    @Test
    void isTokenExpired_returnsTrueForMalformedOrGarbageToken() {
        assertTrue(service.isTokenExpired("not-a-jwt"));
        assertTrue(service.isTokenExpired(""));
    }
}