package com.admitflow.Security.Auth.Filter;

import java.io.IOException;
import java.time.Duration;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.admitflow.Redis.Service.RateLimitService;
import com.admitflow.Redis.Service.RateLimitService.RateLimitResult;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REGISTER_PATH_STAFF = "/api/v1/auth/register/staff";
    private static final String REGISTER_PATH_APPLICANT = "/api/v1/auth/register/applicant";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int LOGIN_MAX_REQUESTS = 10;
    private static final int REGISTER_MAX_REQUESTS = 5;
    private static final int REFRESH_MAX_REQUESTS = 20;
    private static final int GENERAL_MAX_REQUESTS = 30;

    private final RateLimitService rateLimitService;

    public AuthRateLimitFilter(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    // @Override
    // --------- ONLY USE IF RATE LIMIT SPECIFIC FOR AUTH URLs
    // protected boolean shouldNotFilter(HttpServletRequest request) {
    //     if (!HttpMethod.POST.matches(request.getMethod())) {
    //         return true;
    //     }
    //     String path = normalizePath(request);
    //     return !(
    //         path.equals(LOGIN_PATH) ||
    //         path.equals(REGISTER_PATH) ||
    //         path.equals(REFRESH_PATH));
    // }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = normalizePath(request);
        int maxRequests = maxRequestsFor(path);
        String clientIp = extractClientIp(request);
        String key = "auth:" + endpointTag(path) + ":" + clientIp;

        RateLimitResult result = rateLimitService.consume(key, maxRequests, WINDOW);

        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remainingRequests()));

        if (!result.allowed()) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String normalizePath(HttpServletRequest request) {
        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private int maxRequestsFor(String path) {
        return switch (path) {
            case REGISTER_PATH_APPLICANT,REGISTER_PATH_STAFF -> REGISTER_MAX_REQUESTS;
            case REFRESH_PATH -> REFRESH_MAX_REQUESTS;
            case LOGIN_PATH -> LOGIN_MAX_REQUESTS;
            default -> GENERAL_MAX_REQUESTS;
        };
    }

    private String endpointTag(String path) {
        return switch (path) {
            case LOGIN_PATH -> "login";
            case REGISTER_PATH_APPLICANT -> "register_applicant";
            case REGISTER_PATH_STAFF -> "register_staff";
            case REFRESH_PATH -> "refresh";
            default -> "auth";
        };
    }

    private String extractClientIp(HttpServletRequest request) {
        // Only trust X-Forwarded-For if a trusted reverse proxy sets/overwrites it
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}