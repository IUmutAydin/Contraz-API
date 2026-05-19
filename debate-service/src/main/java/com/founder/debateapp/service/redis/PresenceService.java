package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private static final String USER_KEY_PREFIX = "presence:user:";
    private static final String ONLINE_KEY = "presence:online";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

    public void heartbeat(Integer userId, Integer debateId) {
        long ttlSeconds = redisProperties.getPresence().getUserTtlSeconds();

        var userKey = USER_KEY_PREFIX + userId;
        Map<String, String> fields = new HashMap<>();
        fields.put("status", "ONLINE");
        fields.put("lastSeen", Instant.now().toString());
        fields.put("currentDebate", debateId != null ? debateId.toString() : "");
        redisTemplate.opsForHash().putAll(userKey, fields);
        redisTemplate.expire(userKey, Duration.ofSeconds(ttlSeconds));

        redisTemplate.opsForSet().add(ONLINE_KEY, userId.toString());
        redisTemplate.expire(ONLINE_KEY, Duration.ofSeconds(ttlSeconds * 2));

        log.debug("Presence heartbeat for userId={}, debateId={}", userId, debateId);
    }

    public Set<Object> getOnlineUserIds() {
        return redisTemplate.opsForSet().members(ONLINE_KEY);
    }

    @Scheduled(fixedDelayString = "${redis.presence.cleanup-interval-ms:60000}")
    public void cleanupStaleEntries() {
        Set<Object> onlineIds = redisTemplate.opsForSet().members(ONLINE_KEY);
        if (onlineIds == null || onlineIds.isEmpty()) return;

        List<Object> staleIds = new ArrayList<>();
        for (Object id : onlineIds) {
            if (!redisTemplate.hasKey(USER_KEY_PREFIX + id)) {
                staleIds.add(id);
            }
        }

        if (!staleIds.isEmpty()) {
            redisTemplate.opsForSet().remove(ONLINE_KEY, staleIds.toArray());
            log.debug("Cleaned up {} stale presence entries", staleIds.size());
        }
    }
}
