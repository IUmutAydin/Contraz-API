package com.founder.debateservice.service.redis;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.mapper.vote.MvpVoteMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import static java.util.Comparator.comparingLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateMvpVoteCacheService {

    private static final String MVP_VOTES_KEY_PREFIX = "debate:mvp-votes:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final RedisScript<Long> mvpVoteDeltaScript;
    private final UserProfileCacheService userProfileCacheService;
    private final MvpVoteMapper mvpVoteMapper;

    public void incrementVote(Integer debateId, Integer candidateId) {
        redisTemplate.execute(mvpVoteDeltaScript,
                List.of(MVP_VOTES_KEY_PREFIX + debateId),
                candidateId.toString(), "1", String.valueOf(redisProperties.getDebateTtlSeconds()));
        log.debug("Incremented MVP vote for debateId={}, candidateId={}", debateId, candidateId);
    }

    public void decrementVote(Integer debateId, Integer candidateId) {
        redisTemplate.execute(mvpVoteDeltaScript,
                List.of(MVP_VOTES_KEY_PREFIX + debateId),
                candidateId.toString(), "-1", String.valueOf(redisProperties.getDebateTtlSeconds()));
        log.debug("Decremented MVP vote for debateId={}, candidateId={}", debateId, candidateId);
    }

    public List<MvpVoteResult> getCachedMvpVotes(Integer debateId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(MVP_VOTES_KEY_PREFIX + debateId);
        if (raw.isEmpty()) return null;

        var voteCounts = new ArrayList<Entry<Integer, Long>>(raw.size());
        for (var entry : raw.entrySet()) {
            voteCounts.add(Map.entry(
                    Integer.valueOf(entry.getKey().toString()), Long.valueOf(entry.getValue().toString())));
        }
        voteCounts.sort(comparingLong(Entry<Integer, Long>::getValue)
                .reversed()
                .thenComparingInt(Entry::getKey));

        var candidateIds = new LinkedHashSet<Integer>();
        for (var voteCount : voteCounts) {
            candidateIds.add(voteCount.getKey());
        }
        var profiles = userProfileCacheService.getOrLoadBatch(candidateIds);
        var results = new ArrayList<MvpVoteResult>(voteCounts.size());
        for (var voteCount : voteCounts) {
            results.add(mvpVoteMapper.toResult(
                    voteCount.getKey(), voteCount.getValue(), profiles.get(voteCount.getKey())));
        }
        return results;
    }

    public void invalidateMvpVotes(Integer debateId) {
        redisTemplate.delete(MVP_VOTES_KEY_PREFIX + debateId);
    }
}
