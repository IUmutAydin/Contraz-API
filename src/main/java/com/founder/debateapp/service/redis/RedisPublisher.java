package com.founder.debateapp.service.redis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisPublisher {

    private final RedisTemplate<String, Object> redisTemplate;

    public void publishToDebate(Integer debateId, String eventType, Object payload) {
        String channel = "debate:" + debateId;
        Map<String, Object> message = Map.of(
                "type", eventType,
                "payload", payload,
                "debateId", debateId,
                "timestamp", Instant.now().toString()
        );
        redisTemplate.convertAndSend(channel, message);
        log.debug("Published {} to channel {}", eventType, channel);
    }

    public void publishToUser(Integer userId, String eventType, Object payload) {
        String channel = "user:" + userId;
        Map<String, Object> message = Map.of(
                "type", eventType,
                "payload", payload,
                "userId", userId,
                "timestamp", Instant.now().toString()
        );
        redisTemplate.convertAndSend(channel, message);
        log.debug("Published {} to channel {}", eventType, channel);
    }
}
