package com.admitflow.Security.Auth.Filter;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.admitflow.Security.Auth.Service.JWTService;
import com.admitflow.Security.Auth.Service.UserDetailServiceImpl;

import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class JWTFilter extends OncePerRequestFilter {

    private final JWTService jwtService;
    private final UserDetailServiceImpl userService;

    @Autowired
    public JWTFilter(JWTService jwtService, UserDetailServiceImpl userService) {
        this.jwtService = jwtService;
        this.userService = userService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);
                String username = jwtService.extractUserName(token);

                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    Long userId = jwtService.extractUserId(token);
                    Long institutionId = jwtService.extractInstitutionId(token);

                    UserDetails details = resolveUserDetails(username, userId, institutionId);

                    if (jwtService.isValidToken(token, details)) {
                        UsernamePasswordAuthenticationToken authToken =
                                new UsernamePasswordAuthenticationToken(
                                        details, null, details.getAuthorities());
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            }
        } catch (ExpiredJwtException e) {
            log.debug("JWT expired for {} {}: {}", request.getMethod(), request.getRequestURI(), e.getMessage());
            request.setAttribute("expired_exception_message", "Your token has expired. Please log in again.");
        } catch (Exception e) {
            log.warn("JWT validation failed for {} {}: {}", request.getMethod(), request.getRequestURI(), e.getMessage(), e);
            request.setAttribute("expired_exception_message", "Invalid Token");
        }

        filterChain.doFilter(request, response);
    }

    private UserDetails resolveUserDetails(String username, Long userId, Long institutionId) {
        if (userId != null) {
            return userService.loadUserById(userId);
        }
        if (institutionId != null) {
            return userService.loadUserByEmailAndInstitution(username, institutionId);
        }
        return userService.loadUserByUsername(username);
    }
}