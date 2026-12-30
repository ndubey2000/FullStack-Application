package com.admitflow.Security.Auth.Service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j 
@Service 
public class CookieService {
    private final boolean secureCookie;
    private final String sameSitePolicy;
    @Autowired 
    public CookieService(
        @Value("${software.cookie.secure:true}") String secureCookie, 
        @Value("${software.cookie.sameSite:Lax}") String sameSitePolicy
    ){
        this.secureCookie=secureCookie.equalsIgnoreCase("false");
        this.sameSitePolicy=sameSitePolicy;
    }
    public ResponseCookie buildCookie(String key,String value, Duration maxAge, String path) {
        return ResponseCookie.from(key, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite(sameSitePolicy)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
