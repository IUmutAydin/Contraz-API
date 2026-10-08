package com.founder.debateservice.service.redis;

import com.founder.debateservice.config.RedisProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class PresenceTimerService {

    public static final String DEBATE_DEPLETE_KEY_PREFIX = "debate:deplete:";
    public static final String PARTICIPANT_GRACE_KEY_PREFIX = "debate:participant:grace:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

    public void startParticipantGrace(Integer debateId, Integer userId) {
        if (debateId == null || userId == null) return;
        redisTemplate.opsForValue().set(
                participantGraceKey(debateId, userId),
                "participant-grace",
                Duration.ofSeconds(redisProperties.getParticipantGraceSeconds()));
    }

    public void startDebateDepletion(Integer debateId) {
        if (debateId == null) return;
        redisTemplate.opsForValue().set(
                debateDepletionKey(debateId),
                "debate-depletion",
                Duration.ofSeconds(redisProperties.getDebateDepletionGraceSeconds()));
    }

    public static String participantGraceKey(Integer debateId, Integer userId) {
        return PARTICIPANT_GRACE_KEY_PREFIX + debateId + ":" + userId;
    }

    public static String debateDepletionKey(Integer debateId) {
        return DEBATE_DEPLETE_KEY_PREFIX + debateId;
    }
}
