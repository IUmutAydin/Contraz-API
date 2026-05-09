package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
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
        var hashOps = redisTemplate.opsForHash();

        hashOps.put(userKey, "status", "ONLINE");
        hashOps.put(userKey, "lastSeen", Instant.now().toString());
        hashOps.put(userKey, "currentDebate", debateId != null ? debateId.toString() : "");
        redisTemplate.expire(userKey, Duration.ofSeconds(ttlSeconds));

        redisTemplate.opsForSet().add(ONLINE_KEY, userId.toString());

        log.debug("Presence heartbeat for userId={}, debateId={}", userId, debateId);
    }

    public void goOffline(Integer userId) {
        redisTemplate.delete(USER_KEY_PREFIX + userId);
        redisTemplate.opsForSet().remove(ONLINE_KEY, userId.toString());
        log.debug("User userId={} went offline", userId);
    }

    public boolean isOnline(Integer userId) {
        return redisTemplate.opsForSet().isMember(ONLINE_KEY, userId.toString());
    }

    public Set<Object> getOnlineUserIds() {
        return redisTemplate.opsForSet().members(ONLINE_KEY);
    }

    @Scheduled(fixedDelayString = "${redis.presence.cleanup-interval-ms:60000}")
    public void cleanupStaleEntries() {
        Set<Object> onlineIds = redisTemplate.opsForSet().members(ONLINE_KEY);
        if (onlineIds == null || onlineIds.isEmpty()) return;

        int removed = 0;
        for (Object id : onlineIds) {
            if (!redisTemplate.hasKey(USER_KEY_PREFIX + id)) {
                redisTemplate.opsForSet().remove(ONLINE_KEY, id);
                removed++;
            }
        }

        if (removed > 0) {
            log.debug("Cleaned up {} stale presence entries", removed);
        }
    }
}
