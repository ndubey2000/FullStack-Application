package com.admitflow.Security.Auth.AuthErrors;

import java.util.Map;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.admitflow.Security.Auth.Utility.SecurityErrorResponseMapper;

import io.jsonwebtoken.io.IOException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class DelegatedAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException, java.io.IOException {

        response.setContentType("application/json");
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

        String msg = request.getAttribute("expired_exception_message") != null
                ? (String) request.getAttribute("expired_exception_message")
                : "Token is invalid or expired";
                
        Map<String, Object> body = SecurityErrorResponseMapper.mapErrorResponse(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized", msg, request.getServletPath());

        final ObjectMapper mapper = new ObjectMapper();
        mapper.writeValue(response.getOutputStream(), body);
    }
}
