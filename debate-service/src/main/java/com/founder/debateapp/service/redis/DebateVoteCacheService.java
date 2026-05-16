package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;

import static com.founder.debateapp.service.redis.RedisHelper.toLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateVoteCacheService {

    private static final String VOTES_KEY_PREFIX = "debate:votes:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

    public void incrementVote(Integer debateId, String side) {
        String key = VOTES_KEY_PREFIX + debateId;
        redisTemplate.opsForHash().increment(key, side, 1);
        redisTemplate.expire(key, Duration.ofSeconds(redisProperties.getCache().getDebateTtlSeconds()));
        log.debug("Incremented vote for debateId={}, side={}", debateId, side);
    }

    public void decrementVote(Integer debateId, String side) {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + debateId, side, -1);
        log.debug("Decremented vote for debateId={}, side={}", debateId, side);
    }

    public VoteCountResponse getCachedVoteCounts(Integer debateId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + debateId);
        if (raw.isEmpty()) return null;
        long forVotes = toLong(raw.get("FOR"));
        long againstVotes = toLong(raw.get("AGAINST"));
        return new VoteCountResponse(forVotes, againstVotes, forVotes + againstVotes);
    }

    public void invalidateVotes(Integer debateId) {
        redisTemplate.delete(VOTES_KEY_PREFIX + debateId);
    }
}
