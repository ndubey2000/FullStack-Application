package com.admitflow.unit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.admitflow.Security.Auth.Service.RefreshTokenService;

class RefreshTokenServiceTest {

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService();
        String base64Secret = Base64.getEncoder()
                .encodeToString("test-refresh-secret-key-must-be-at-least-32-bytes!".getBytes());
        ReflectionTestUtils.setField(service, "secretKey", base64Secret);
        ReflectionTestUtils.setField(service, "refreshTokenLife", 604_800_000L);
    }

    @Test
    void generateToken_producesDistinctTokensOnBackToBackCalls() {
        String t1 = service.generateToken("admin@admitflow.com");
        String t2 = service.generateToken("admin@admitflow.com");

        assertNotEquals(t1, t2);
        assertEquals("admin@admitflow.com", service.extractUserName(t1));
        assertEquals("admin@admitflow.com", service.extractUserName(t2));
    }
}
