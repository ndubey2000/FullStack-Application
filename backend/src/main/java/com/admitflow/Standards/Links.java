package com.admitflow.Standards;

public final class Links {

    private Links() {}

    public static final String[] PUBLIC_ENDPOINTS = {
            "/api/v1/auth/register/applicant",
            "/api/v1/auth/login",
            "/api/v1/auth/login/institution",
            "/api/v1/auth/refresh",

            // Spring / error & health
            "/error",
            "/actuator/health",

            // OpenAPI / Swagger UI
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",

            // Realtime handshake (auth enforced at STOMP/channel level if required)
            "/ws/**",

            // Public static/landing routes
            "/home/**",
            "/api/v1/public/**"
    };
}