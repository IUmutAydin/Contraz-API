package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateCacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private RedisProperties redisProperties;

    @Mock
    private CacheMapper cacheMapper;

    @Mock
    private SessionService sessionService;

    @Mock
    private HashOperations<String, Object, Object> hashOps;

    @Mock
    private SetOperations<String, Object> setOps;

    @InjectMocks
    private DebateCacheService service;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setDebateTtlSeconds(7200L);
        cacheConfig.setProfileTtlSeconds(43200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
    }

    private DebateSessionDocument createSessionDocument() {
        return DebateSessionDocument.builder()
                .debateId(1)
                .title("Test Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .creator(UserEmbed.builder()
                        .userId(100)
                        .firstName("John")
                        .lastName("Doe")
                        .userName("johndoe")
                        .build())
                .durationMinutes(30)
                .build();
    }

    private CachedLiveDebate createCachedLiveDebate() {
        return CachedLiveDebate.builder()
                .id("1")
                .title("Test Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags("")
                .creator(CachedLiveDebate.Creator.builder()
                        .userId(100)
                        .firstName("John")
                        .lastName("Doe")
                        .userName("johndoe")
                        .build())
                .durationMinutes(30)
                .build();
    }

    @Test
    void cacheLiveDebate_validDocument_shouldPutHashExpireAndAddToSet() {
        var document = createSessionDocument();
        var cached = createCachedLiveDebate();
        when(cacheMapper.toCachedLiveDebate(document)).thenReturn(cached);

        service.cacheLiveDebate(document);

        verify(hashOps).putAll(eq("debate:live:1"), eq(cached.toMap()));
        verify(redisTemplate).expire(eq("debate:live:1"), eq(Duration.ofSeconds(7200L)));
        verify(setOps).add("debate:live:ids", "1");
    }

    @Test
    void invalidateDebate_withParticipants_shouldDeleteAllRelatedKeysAndRemoveFromSet() {
        when(setOps.members("debate:participants:1")).thenReturn(Set.of((Object) "100", (Object) "200"));

        service.invalidateDebate(1);

        verify(redisTemplate).delete("debate:live:1");
        verify(redisTemplate).delete("debate:votes:1");
        verify(redisTemplate).delete("debate:participant:1:100");
        verify(redisTemplate).delete("debate:participant:1:200");
        verify(redisTemplate).delete("debate:participants:1");
        verify(setOps).remove("debate:live:ids", "1");
    }

    @Test
    void invalidateDebate_noParticipants_shouldDeleteOnlyDebateAndVoteKeys() {
        when(setOps.members("debate:participants:1")).thenReturn(Set.of());

        service.invalidateDebate(1);

        verify(redisTemplate).delete("debate:live:1");
        verify(redisTemplate).delete("debate:votes:1");
        verify(redisTemplate).delete("debate:participants:1");
        verify(setOps).remove("debate:live:ids", "1");
    }

    @Test
    void cacheParticipant_validParams_shouldPutAllAndExpire() {
        service.cacheParticipant(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");

        verify(hashOps).putAll(eq("debate:participant:1:100"), anyMap());
        verify(redisTemplate).expire(eq("debate:participant:1:100"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void addParticipantToSet_validParams_shouldAddAndExpire() {
        service.addParticipantToSet(1, 100);

        verify(setOps).add("debate:participants:1", "100");
        verify(redisTemplate).expire(eq("debate:participants:1"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void removeParticipant_validParams_shouldDeleteKeyAndRemoveFromSet() {
        service.removeParticipant(1, 100);

        verify(redisTemplate).delete("debate:participant:1:100");
        verify(setOps).remove("debate:participants:1", "100");
    }

    @Test
    void updateParticipantSide_validParams_shouldPutSideField() {
        service.updateParticipantSide(1, 100, "AGAINST");

        verify(hashOps).put("debate:participant:1:100", "side", "AGAINST");
    }

    @Test
    void updateParticipantRole_validParams_shouldPutRoleField() {
        service.updateParticipantRole(1, 100, "MODERATOR");

        verify(hashOps).put("debate:participant:1:100", "role", "MODERATOR");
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

        assertThat(result).isNotNull();
        assertThat(result.forVotes()).isEqualTo(10L);
        assertThat(result.againstVotes()).isEqualTo(0L);
        assertThat(result.totalVotes()).isEqualTo(10L);
    }

    @Test
    void upsertLiveDebate_sessionFound_shouldCache() {
        var document = createSessionDocument();
        var cached = createCachedLiveDebate();
        when(sessionService.findByDebateId(1)).thenReturn(Optional.of(document));
        when(cacheMapper.toCachedLiveDebate(document)).thenReturn(cached);

        service.upsertLiveDebate(1);

        verify(hashOps).putAll(eq("debate:live:1"), eq(cached.toMap()));
        verify(redisTemplate).expire(eq("debate:live:1"), any(Duration.class));
        verify(setOps).add("debate:live:ids", "1");
    }

    @Test
    void upsertLiveDebate_sessionNotFound_shouldNotCache() {
        when(sessionService.findByDebateId(1)).thenReturn(Optional.empty());

        service.upsertLiveDebate(1);

        verifyNoInteractions(hashOps);
        verifyNoInteractions(setOps);
        verify(redisTemplate, never()).expire(anyString(), any());
    }

    @Test
    void refreshLiveDebate_debateCached_shouldRefresh() {
        var document = createSessionDocument();
        var cached = createCachedLiveDebate();
        when(redisTemplate.hasKey("debate:live:1")).thenReturn(true);
        when(sessionService.findByDebateId(1)).thenReturn(Optional.of(document));
        when(cacheMapper.toCachedLiveDebate(document)).thenReturn(cached);

        service.refreshLiveDebate(1);

        verify(hashOps).putAll(eq("debate:live:1"), eq(cached.toMap()));
        verify(redisTemplate).expire(eq("debate:live:1"), any(Duration.class));
    }

    @Test
    void refreshLiveDebate_debateNotCached_shouldSkip() {
        when(redisTemplate.hasKey("debate:live:1")).thenReturn(false);

        service.refreshLiveDebate(1);

        verify(sessionService, never()).findByDebateId(any());
        verifyNoInteractions(hashOps);
    }
}
