package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.fixture.DocumentFixture;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private RedisProperties.Cache cacheProperties;
    @Mock private CacheMapper cacheMapper;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private SetOperations<String, Object> setOps;

    @InjectMocks private DebateCacheService debateCacheService;

    private CachedLiveDebate cachedDebate() {
        return CachedLiveDebate.builder()
                .id("1").title("Test").topic("Topic").status("LIVE")
                .format("OPEN").visibility("PUBLIC").tags("test")
                .creatorId(1).creatorFirstName("Ali").creatorLastName("Veli")
                .creatorUserName("aliveli").startedAt(Instant.now().toString())
                .durationMinutes(60).createdAt(Instant.now().toString())
                .build();
    }

    @Test
    void cacheLiveDebate_shouldPutHashAndAddToLiveIds() {
        var doc = DocumentFixture.publicSession(1);
        when(redisProperties.getCache()).thenReturn(cacheProperties);
        when(cacheProperties.getDebateTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(cacheMapper.toCachedLiveDebate(doc)).thenReturn(cachedDebate());

        debateCacheService.cacheLiveDebate(doc);

        verify(hashOps).putAll(eq("debate:live:1"), anyMap());
        verify(redisTemplate).expire(eq("debate:live:1"), eq(Duration.ofSeconds(7200)));
        verify(setOps).add("debate:live:ids", "1");
    }

    @Test
    void isDebateCached_shouldReturnTrue() {
        when(redisTemplate.hasKey("debate:live:1")).thenReturn(true);
        assertThat(debateCacheService.isDebateCached(1)).isTrue();
    }

    @Test
    void invalidateDebate_shouldDeleteAllKeys() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.members("debate:participants:1")).thenReturn(null);

        debateCacheService.invalidateDebate(1);

        verify(redisTemplate).delete("debate:live:1");
        verify(redisTemplate).delete("debate:votes:1");
        verify(redisTemplate).delete("debate:participants:1");
        verify(setOps).remove("debate:live:ids", "1");
    }

    @Test
    void cacheParticipant_shouldPutHashAndAddToSet() {
        when(redisProperties.getCache()).thenReturn(cacheProperties);
        when(cacheProperties.getDebateTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        debateCacheService.cacheParticipant(1, 2, "FOR", "PARTICIPANT", "ACCEPTED");

        verify(hashOps).putAll(eq("debate:participant:1:2"), anyMap());
        verify(setOps).add("debate:participants:1", "2");
    }

    @Test
    void removeParticipant_shouldDeleteHashAndRemoveFromSet() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        debateCacheService.removeParticipant(1, 2);

        verify(redisTemplate).delete("debate:participant:1:2");
        verify(setOps).remove("debate:participants:1", "2");
    }

    @Test
    void updateParticipantSide_shouldPutSingleField() {
        when(redisTemplate.opsForHash()).thenReturn(hashOps);

        debateCacheService.updateParticipantSide(1, 2, "AGAINST");

        verify(hashOps).put("debate:participant:1:2", "side", "AGAINST");
    }

    @Test
    void incrementVote_shouldIncrementHash() {
        when(redisProperties.getCache()).thenReturn(cacheProperties);
        when(cacheProperties.getDebateTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);

        debateCacheService.incrementVote(1, "FOR");

        verify(hashOps).increment("debate:votes:1", "FOR", 1);
    }

    @Test
    void decrementVote_shouldDecrementHash() {
        when(redisTemplate.opsForHash()).thenReturn(hashOps);

        debateCacheService.decrementVote(1, "FOR");

        verify(hashOps).increment("debate:votes:1", "FOR", -1);
    }

    @Test
    void getCachedVoteCounts_shouldReturnResponse() {
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries("debate:votes:1")).thenReturn(Map.of("FOR", "5", "AGAINST", "3"));

        VoteCountResponse result = debateCacheService.getCachedVoteCounts(1);

        assertThat(result.forVotes()).isEqualTo(5);
        assertThat(result.againstVotes()).isEqualTo(3);
        assertThat(result.totalVotes()).isEqualTo(8);
    }

    @Test
    void getCachedVoteCounts_shouldReturnNullWhenEmpty() {
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries("debate:votes:1")).thenReturn(Map.of());

        assertThat(debateCacheService.getCachedVoteCounts(1)).isNull();
    }

    @Test
    void getCachedParticipantCount_shouldReturnSetSize() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.size("debate:participants:1")).thenReturn(3L);

        assertThat(debateCacheService.getCachedParticipantCount(1)).isEqualTo(3);
    }

    @Test
    void isParticipantsCached_shouldReturnTrue() {
        when(redisTemplate.hasKey("debate:participants:1")).thenReturn(true);
        assertThat(debateCacheService.isParticipantsCached(1)).isTrue();
    }

    @Test
    void warmUp_shouldCacheAllDebates() {
        var doc1 = DocumentFixture.publicSession(1);
        var doc2 = DocumentFixture.publicSession(2);
        when(redisProperties.getCache()).thenReturn(cacheProperties);
        when(cacheProperties.getDebateTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(cacheMapper.toCachedLiveDebate(any())).thenReturn(cachedDebate());

        debateCacheService.warmUp(List.of(doc1, doc2));

        verify(cacheMapper, times(2)).toCachedLiveDebate(any());
    }
}
