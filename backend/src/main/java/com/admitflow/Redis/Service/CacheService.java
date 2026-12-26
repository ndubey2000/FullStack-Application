package com.admitflow.Redis.Service;

import java.time.Duration;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class CacheService {

    private static final String CACHE_PREFIX = "cache:";

    private final RedisTemplate<String, Object> jsonRedisTemplate;

    public CacheService(RedisTemplate<String, Object> jsonRedisTemplate) {
        this.jsonRedisTemplate = jsonRedisTemplate;
    }

    public <T> void put(String key, T value, Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("TTL must be positive");
        }
        try {
            jsonRedisTemplate.opsForValue().set(namespaced(key), value, ttl);
        } catch (DataAccessException ignored) {
            // Keep callers resilient if Redis is temporarily unavailable
        }
    }

    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            Object raw = jsonRedisTemplate.opsForValue().get(namespaced(key));
            if (raw == null || !type.isInstance(raw)) {
                return Optional.empty();
            }
            return Optional.of(type.cast(raw));
        } catch (DataAccessException ex) {
            return Optional.empty();
        }
    }

    public void evict(String key) {
        try {
            jsonRedisTemplate.delete(namespaced(key));
        } catch (DataAccessException ignored) {
            // Ignore transient Redis errors during eviction
        }
    }

    private String namespaced(String key) {
        return key.startsWith(CACHE_PREFIX) ? key : CACHE_PREFIX + key;
    }
}