package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
    private UserProfileCacheService userProfileCacheService;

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

    private Map<Object, Object> rawDebateMap(String id) {
        Map<Object, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("title", "Test Debate");
        map.put("status", "LIVE");
        map.put("format", "ONE_VS_ONE");
        map.put("visibility", "PUBLIC");
        map.put("tags", "");
        map.put("creatorId", "100");
        map.put("creatorFirstName", "John");
        map.put("creatorLastName", "Doe");
        map.put("creatorUserName", "johndoe");
        map.put("scheduledAt", "");
        map.put("startedAt", "");
        map.put("durationMinutes", "30");
        map.put("createdAt", "");
        return map;
    }

    @Test
    void getAllCachedLiveDebates_withData_shouldReturnParsedDebates() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of("1", "2"));
        when(hashOps.entries("debate:live:1")).thenReturn(rawDebateMap("1"));
        when(hashOps.entries("debate:live:2")).thenReturn(rawDebateMap("2"));

        var result = service.getAllCachedLiveDebates();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(CachedLiveDebate::id)
                .containsExactlyInAnyOrder("1", "2");
        assertThat(result).allSatisfy(d -> assertThat(d.title()).isEqualTo("Test Debate"));
        verify(setOps, never()).remove(anyString(), any());
    }

    @Test
    void getAllCachedLiveDebates_staleId_shouldRemoveFromSet() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of("1"));
        when(hashOps.entries("debate:live:1")).thenReturn(Map.of());

        var result = service.getAllCachedLiveDebates();

        assertThat(result).isEmpty();
        verify(setOps).remove("debate:live:ids", "1");
    }

    @Test
    void getAllCachedLiveDebates_emptySet_shouldReturnEmptyList() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of());

        var result = service.getAllCachedLiveDebates();

        assertThat(result).isEmpty();
        verify(hashOps, never()).entries(anyString());
    }

    @Test
    void getAllCachedLiveDebateIds_withData_shouldReturnIntegerList() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of("1", "2"));

        var result = service.getAllCachedLiveDebateIds();

        assertThat(result).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void getAllCachedLiveDebateIds_emptySet_shouldReturnEmptyList() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of());

        var result = service.getAllCachedLiveDebateIds();

        assertThat(result).isEmpty();
    }

    @Test
    void isParticipantsCached_exists_shouldReturnTrue() {
        when(redisTemplate.hasKey("debate:participants:1")).thenReturn(true);

        var result = service.isParticipantsCached(1);

        assertThat(result).isTrue();
    }

    @Test
    void isParticipantsCached_notExists_shouldReturnFalse() {
        when(redisTemplate.hasKey("debate:participants:1")).thenReturn(false);

        var result = service.isParticipantsCached(1);

        assertThat(result).isFalse();
    }

    @Test
    void getCachedParticipantCount_withMembers_shouldReturnCount() {
        when(setOps.size("debate:participants:1")).thenReturn(5L);

        var result = service.getCachedParticipantCount(1);

        assertThat(result).isEqualTo(5);
    }

    @Test
    void getCachedParticipantCount_nullResult_shouldReturnZero() {
        when(setOps.size("debate:participants:1")).thenReturn(null);

        var result = service.getCachedParticipantCount(1);

        assertThat(result).isZero();
    }

    @Test
    void warmUp_multipleDebates_shouldCacheEach() {
        var doc1 = createSessionDocument();
        var doc2 = DebateSessionDocument.builder()
                .debateId(2)
                .title("Another Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(200).firstName("Jane").lastName("Doe").userName("janedoe").build())
                .durationMinutes(45)
                .build();
        var cached1 = createCachedLiveDebate();
        var cached2 = CachedLiveDebate.builder()
                .id("2")
                .title("Another Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags("")
                .creator(CachedLiveDebate.Creator.builder().userId(200).firstName("Jane").lastName("Doe").userName("janedoe").build())
                .durationMinutes(45)
                .build();
        when(cacheMapper.toCachedLiveDebate(doc1)).thenReturn(cached1);
        when(cacheMapper.toCachedLiveDebate(doc2)).thenReturn(cached2);

        service.warmUp(List.of(doc1, doc2));

        verify(cacheMapper).toCachedLiveDebate(doc1);
        verify(cacheMapper).toCachedLiveDebate(doc2);
        verify(hashOps, times(2)).putAll(anyString(), anyMap());
        verify(redisTemplate, times(2)).expire(anyString(), any(Duration.class));
        verify(setOps, times(2)).add(anyString(), anyString());
    }

    @Test
    void getCachedParticipant_shouldReturnFromHash() {
        Map<Object, Object> raw = Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED");
        when(hashOps.entries("debate:participant:1:10")).thenReturn(raw);

        var result = service.getCachedParticipant(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.side()).isEqualTo("FOR");
        assertThat(result.role()).isEqualTo("PARTICIPANT");
        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void getCachedParticipant_notCached_shouldReturnNull() {
        when(hashOps.entries("debate:participant:1:10")).thenReturn(Map.of());

        var result = service.getCachedParticipant(1, 10);

        assertThat(result).isNull();
    }

    @Test
    void getCachedParticipantIds_shouldReturnSetMembers() {
        when(setOps.members("debate:participants:1")).thenReturn(Set.of((Object) "10", (Object) "20"));

        var result = service.getCachedParticipantIds(1);

        assertThat(result).containsExactlyInAnyOrder(10, 20);
    }

    @Test
    void getLiveParticipants_shouldAssembleWithProfiles() {
        var pageable = PageRequest.of(0, 10);
        when(setOps.members("debate:participants:1")).thenReturn(Set.of((Object) "10", (Object) "20"));

        Map<Object, Object> hash10 = Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED");
        Map<Object, Object> hash20 = Map.of("side", "AGAINST", "role", "PARTICIPANT", "status", "ACCEPTED");
        when(hashOps.entries("debate:participant:1:10")).thenReturn(hash10);
        when(hashOps.entries("debate:participant:1:20")).thenReturn(hash20);

        var profile10 = CachedUserProfile.builder().userId(10).firstName("John").lastName("Doe").username("john").profilePictureId(null).build();
        var profile20 = CachedUserProfile.builder().userId(20).firstName("Jane").lastName("Smith").username("jane").profilePictureId(null).build();
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class)))
                .thenReturn(Map.of(10, profile10, 20, profile20));

        var result = service.getLiveParticipants(1, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void getLiveParticipants_withStatus_shouldFilter() {
        var pageable = PageRequest.of(0, 10);
        when(setOps.members("debate:participants:1")).thenReturn(Set.of((Object) "10", (Object) "20"));

        Map<Object, Object> hash10 = Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED");
        Map<Object, Object> hash20 = Map.of("side", "AGAINST", "role", "PARTICIPANT", "status", "KICKED");
        when(hashOps.entries("debate:participant:1:10")).thenReturn(hash10);
        when(hashOps.entries("debate:participant:1:20")).thenReturn(hash20);

        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class)))
                .thenReturn(Map.of());

        var result = service.getLiveParticipants(1, "ACCEPTED", pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }
}
