package com.admitflow.Security.Auth.Service;

import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.admitflow.Standards.Time;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JWTService {

    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_TENANT_ID = "tid";

    @Value("${app.jwt.access-token-secret}")
    private String secretKey;

    @Value("${app.jwt.access-token-ttl}")
    private long accessTokenLife;

    public String generateToken(String username) {
        return generateToken(username, null, null);
    }

    public String generateToken(String username, Long userId, Long institutionId) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("jti", UUID.randomUUID().toString());
        if (userId != null) {
            claims.put(CLAIM_USER_ID, userId);
        }
        if (institutionId != null) {
            claims.put(CLAIM_TENANT_ID, institutionId);
        }

        return Jwts.builder()
                .claims()
                .add(claims)
                .issuedAt(Time.afterNow(0))
                .expiration(Time.afterNow(accessTokenLife))
                .subject(username)
                .and()
                .signWith(getKey())
                .compact();
    }

    private SecretKey getKey() {
        byte[] key = Base64.getDecoder().decode(secretKey);
        return Keys.hmacShaKeyFor(key);
    }

    public String extractUserName(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractUserId(String token) {
        return extractLongClaim(token, CLAIM_USER_ID);
    }

    public Long extractInstitutionId(String token) {
        return extractLongClaim(token, CLAIM_TENANT_ID);
    }

    private Long extractLongClaim(String token, String claimName) {
        Object value = extractAllClaims(token).get(claimName);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public boolean isValidToken(String token, UserDetails details) {
        final String userName = extractUserName(token);
        return (userName.equals(details.getUsername()) && !isTokenExpired(token));
    }

    public boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public Claims extractAllClaims(String token) {
        return Jwts
                .parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimResolver) {
        final Claims claims = extractAllClaims(token);
        return claimResolver.apply(claims);
    }
}