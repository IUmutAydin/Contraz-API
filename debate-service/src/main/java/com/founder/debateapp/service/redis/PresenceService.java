package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.founder.debateapp.service.redis.RedisHelper.toBoolean;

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

        var idList = new ArrayList<>(onlineIds);
        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (Object id : idList) {
                    operations.hasKey(USER_KEY_PREFIX + id);
                }
                return null;
            }
        });

        List<Object> staleIds = new ArrayList<>();
        for (int i = 0; i < idList.size(); i++) {
            if (!toBoolean(results.get(i))) {
                staleIds.add(idList.get(i));
            }
        }

        if (!staleIds.isEmpty()) {
            redisTemplate.opsForSet().remove(ONLINE_KEY, staleIds.toArray());
            log.debug("Cleaned up {} stale presence entries", staleIds.size());
        }
    }
}
