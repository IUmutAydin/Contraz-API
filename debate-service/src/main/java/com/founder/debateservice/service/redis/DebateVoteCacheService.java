package com.founder.debateservice.service.redis;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateVoteCacheService {

    private static final String VOTES_KEY_PREFIX = "debate:votes:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final RedisScript<Long> voteDeltaScript;

    public void incrementVote(Integer debateId, String side) {
        redisTemplate.execute(voteDeltaScript,
                List.of(VOTES_KEY_PREFIX + debateId),
                side, "1", String.valueOf(redisProperties.getDebateTtlSeconds()));
        log.debug("Incremented vote for debateId={}, side={}", debateId, side);
    }

    public void decrementVote(Integer debateId, String side) {
        redisTemplate.execute(voteDeltaScript,
                List.of(VOTES_KEY_PREFIX + debateId),
                side, "-1", String.valueOf(redisProperties.getDebateTtlSeconds()));
        log.debug("Decremented vote for debateId={}, side={}", debateId, side);
    }

    public void cacheVoteStatus(Integer debateId, String voteStatus, Instant voteEndsAt) {
        redisTemplate.opsForHash().put(VOTES_KEY_PREFIX + debateId, "VOTE_STATUS", voteStatus);
        if (voteEndsAt != null) {
            redisTemplate.opsForHash().put(VOTES_KEY_PREFIX + debateId, "VOTE_ENDS_AT", voteEndsAt.toString());
        } else {
            redisTemplate.opsForHash().delete(VOTES_KEY_PREFIX + debateId, "VOTE_ENDS_AT");
        }
        redisTemplate.expire(VOTES_KEY_PREFIX + debateId, Duration.ofSeconds(redisProperties.getDebateTtlSeconds()));
        log.debug("Cached voteStatus={}, voteEndsAt={} for debateId={}", voteStatus, voteEndsAt, debateId);
    }

    public VoteCountResponse getCachedVoteCounts(Integer debateId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + debateId);
        if (raw.isEmpty()) return null;
        long forVotes = parseCount(raw.get("FOR"));
        long againstVotes = parseCount(raw.get("AGAINST"));
        String voteStatus = raw.get("VOTE_STATUS") != null ? raw.get("VOTE_STATUS").toString() : null;
        Instant voteEndsAt = null;
        if (raw.get("VOTE_ENDS_AT") != null) {
            voteEndsAt = Instant.parse(raw.get("VOTE_ENDS_AT").toString());
        }
        return VoteCountResponse.builder()
                .forVotes(forVotes)
                .againstVotes(againstVotes)
                .totalVotes(forVotes + againstVotes)
                .voteStatus(voteStatus)
                .voteEndsAt(voteEndsAt)
                .build();
    }

    public void invalidateVotes(Integer debateId) {
        redisTemplate.delete(VOTES_KEY_PREFIX + debateId);
    }

    private long parseCount(Object val) {
        if (val == null) return 0;
        String s = val.toString();
        return s.isBlank() ? 0 : Long.parseLong(s);
    }
}
