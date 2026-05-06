package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private static final String KEY_PREFIX = "ratelimit:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

    public boolean isAllowed(Integer userId, String endpoint) {
        String key = KEY_PREFIX + userId + ":" + endpoint;
        var valueOps = redisTemplate.opsForValue();

        Integer maxRequests = redisProperties.getRateLimit().getEndpoints().get(endpoint);
        if (maxRequests == null) {
            maxRequests = redisProperties.getRateLimit().getEndpoints().get("global");
        }

        int windowSeconds = getWindowSeconds(endpoint);
        Long current = valueOps.increment(key);

        if (current != null && current == 1) {
            redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
        }

        if (current != null && current > maxRequests) {
            log.debug("Rate limit exceeded for userId={}, endpoint={}", userId, endpoint);
            return false;
        }

        return true;
    }

    public long getRemaining(Integer userId, String endpoint) {
        String key = KEY_PREFIX + userId + ":" + endpoint;
        Integer maxRequests = redisProperties.getRateLimit().getEndpoints().get(endpoint);
        if (maxRequests == null) {
            maxRequests = redisProperties.getRateLimit().getEndpoints().get("global");
        }

        Object val = redisTemplate.opsForValue().get(key);
        long current = val != null ? Long.parseLong(val.toString()) : 0;
        return Math.max(0, maxRequests - current);
    }

    private int getWindowSeconds(String endpoint) {
        if ("debate-create".equals(endpoint)) {
            return redisProperties.getRateLimit().getDebateCreateWindowSeconds();
        }
        return redisProperties.getRateLimit().getDefaultWindowSeconds();
    }
}
