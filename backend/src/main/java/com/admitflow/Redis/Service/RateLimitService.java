package com.admitflow.Redis.Service;

import java.time.Duration;
import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private static final String RATE_LIMIT_PREFIX = "rl:";

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisScript<List> rateLimitScript;

    public RateLimitService(
            StringRedisTemplate stringRedisTemplate,
            RedisScript<?> rateLimitScript) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.rateLimitScript = (RedisScript<List>) rateLimitScript;
    }

    public RateLimitResult consume(String key, int maxRequests, Duration window) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be positive");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive");
        }

        long windowMillis = window.toMillis();
        String namespacedKey = namespaced(key);

        try {
            List<?> rawResult = stringRedisTemplate.execute(
                    rateLimitScript,
                    List.of(namespacedKey),
                    String.valueOf(maxRequests),
                    String.valueOf(windowMillis)
            );

            if (rawResult == null || rawResult.size() < 3) {
                return RateLimitResult.allow(maxRequests, window);
            }

            boolean allowed = toLong(rawResult.get(0), 1L) == 1L;
            long currentCount = toLong(rawResult.get(1), 1L);
            long remainingMillis = Math.max(0L, toLong(rawResult.get(2), windowMillis));
            long remainingRequests = Math.max(0L, maxRequests - currentCount);
            long retryAfterSeconds = Math.max(1L, (remainingMillis + 999L) / 1000L);

            return new RateLimitResult(allowed, remainingRequests, retryAfterSeconds);
        } catch (DataAccessException ex) {
            // Fail-open keeps auth endpoints reachable if Redis is temporarily down
            long fallbackSeconds = Math.max(1L, (windowMillis + 999L) / 1000L);
            return new RateLimitResult(true, maxRequests, fallbackSeconds);
        }
    }

    private String namespaced(String key) {
        return key.startsWith(RATE_LIMIT_PREFIX) ? key : RATE_LIMIT_PREFIX + key;
    }

    private long toLong(Object value, long fallback) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public record RateLimitResult(
            boolean allowed,
            long remainingRequests,
            long retryAfterSeconds) {

        public static RateLimitResult allow(int maxRequests, Duration window) {
            long seconds = Math.max(1L, (window.toMillis() + 999L) / 1000L);
            return new RateLimitResult(true, maxRequests, seconds);
        }
    }
}