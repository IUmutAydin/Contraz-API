package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateVoteCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private HashOperations<String, Object, Object> hashOps;

    private DebateVoteCacheService service;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setDebateTtlSeconds(7200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        service = new DebateVoteCacheService(redisTemplate, redisProperties);
    }

    @Test
    void incrementVote_validParams_shouldIncrementAndExpire() {
        service.incrementVote(1, "FOR");

        verify(hashOps).increment("debate:votes:1", "FOR", 1L);
        verify(redisTemplate).expire(eq("debate:votes:1"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void decrementVote_validParams_shouldDecrement() {
        service.decrementVote(1, "AGAINST");

        verify(hashOps).increment("debate:votes:1", "AGAINST", -1L);
    }

    @Test
    void getCachedVoteCounts_withData_shouldReturnResponse() {
        var raw = new HashMap<>();
        raw.put("FOR", 5L);
        raw.put("AGAINST", 3L);
        when(hashOps.entries("debate:votes:1")).thenReturn(raw);

        var result = service.getCachedVoteCounts(1);

        assertThat(result).isNotNull();
        assertThat(result.forVotes()).isEqualTo(5L);
        assertThat(result.againstVotes()).isEqualTo(3L);
        assertThat(result.totalVotes()).isEqualTo(8L);
    }

    @Test
    void getCachedVoteCounts_emptyHash_shouldReturnNull() {
        when(hashOps.entries("debate:votes:1")).thenReturn(Map.of());

        var result = service.getCachedVoteCounts(1);

        assertThat(result).isNull();
    }

    @Test
    void getCachedVoteCounts_missingKeys_shouldTreatAsZero() {
        var raw = new HashMap<>();
        raw.put("FOR", 10L);
        when(hashOps.entries("debate:votes:1")).thenReturn(raw);

        var result = service.getCachedVoteCounts(1);

        assertThat(result.forVotes()).isEqualTo(10L);
        assertThat(result.againstVotes()).isEqualTo(0L);
        assertThat(result.totalVotes()).isEqualTo(10L);
    }

    @Test
    void invalidateVotes_validDebateId_shouldDeleteKey() {
        service.invalidateVotes(1);

        verify(redisTemplate).delete("debate:votes:1");
    }

    @Test
    void cacheVoteStatus_validParams_shouldPutStatusAndExpire() {
        service.cacheVoteStatus(1, "OPEN");

        verify(hashOps).put("debate:votes:1", "VOTE_STATUS", "OPEN");
        verify(redisTemplate).expire(eq("debate:votes:1"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void getCachedVoteCounts_withVoteStatus_shouldReturnStatus() {
        var raw = new HashMap<>();
        raw.put("FOR", 5L);
        raw.put("AGAINST", 3L);
        raw.put("VOTE_STATUS", "OPEN");
        when(hashOps.entries("debate:votes:1")).thenReturn(raw);

        var result = service.getCachedVoteCounts(1);

        assertThat(result).isNotNull();
        assertThat(result.voteStatus()).isEqualTo("OPEN");
    }

    @Test
    void getCachedVoteCounts_withoutVoteStatus_shouldReturnNullStatus() {
        var raw = new HashMap<>();
        raw.put("FOR", 5L);
        raw.put("AGAINST", 3L);
        when(hashOps.entries("debate:votes:1")).thenReturn(raw);

        var result = service.getCachedVoteCounts(1);

        assertThat(result).isNotNull();
        assertThat(result.voteStatus()).isNull();
    }
}
