package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateLiveCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private CacheMapper cacheMapper;
    @Mock private SessionService sessionService;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private SetOperations<String, Object> setOps;

    private DebateLiveCacheService service;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setDebateTtlSeconds(7200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        service = new DebateLiveCacheService(redisTemplate, redisProperties, cacheMapper, sessionService,
                participantCacheService, voteCacheService);
    }

    private Map<Object, Object> rawDebateMap(String id, String format, String visibility, String tags) {
        Map<Object, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("title", "Test Debate " + id);
        map.put("status", "LIVE");
        map.put("format", format);
        map.put("visibility", visibility);
        map.put("tags", tags);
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

    private Map<Object, Object> rawDebateMapWithTitle(String id, String title, String format, String visibility, String tags) {
        Map<Object, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("title", title);
        map.put("status", "LIVE");
        map.put("format", format);
        map.put("visibility", visibility);
        map.put("tags", tags);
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

    private void setupFiveLiveDebateMocks() {
        Set<Object> ids = new LinkedHashSet<>();
        for (int i = 1; i <= 5; i++) ids.add(String.valueOf(i));
        when(setOps.members("debate:live:ids")).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("3", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("4", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("5", "ONE_VS_ONE", "PUBLIC", "")
        ));
        for (int i = 1; i <= 5; i++) {
            when(participantCacheService.isParticipantsCached(i)).thenReturn(true);
            when(participantCacheService.getCachedParticipantCount(i)).thenReturn(0);
        }
        when(cacheMapper.toListResponse(any(CachedLiveDebate.class))).thenAnswer(inv -> {
            var c = inv.getArgument(0, CachedLiveDebate.class);
            return DebateListResponse.builder().debateId(Integer.parseInt(c.id())).participantCount(0).build();
        });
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

    @Test
    void isDebateCached_shouldCheckKey() {
        when(redisTemplate.hasKey("debate:live:1")).thenReturn(true);

        assertThat(service.isDebateCached(1)).isTrue();
    }

    @Test
    void getFilteredLiveDebates_noFilter_shouldReturnAll() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "TEAM", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, null, null);

        assertThat(result).hasSize(2);
        verify(setOps, never()).remove(anyString(), any());
    }

    @Test
    void getFilteredLiveDebates_formatFilter_shouldReturnMatching() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "TEAM", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(DebateFormat.ONE_VS_ONE, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_visibilityFilter_shouldReturnMatching() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "ONE_VS_ONE", "INVITE_ONLY", "")
        ));

        var result = service.getFilteredLiveDebates(null, DebateVisibility.PUBLIC, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_tagFilter_shouldReturnMatching() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "science,tech"),
                rawDebateMap("2", "ONE_VS_ONE", "PUBLIC", "politics")
        ));

        var result = service.getFilteredLiveDebates(null, null, List.of("tech"), null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_searchFilter_shouldReturnMatching() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "ONE_VS_ONE", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, null, "Test Debate 1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_staleId_shouldRemoveFromSet() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(Map.of()));

        var result = service.getFilteredLiveDebates(null, null, null, null);

        assertThat(result).isEmpty();
        verify(setOps).remove("debate:live:ids", "1");
    }

    @Test
    void getFilteredLiveDebates_emptySet_shouldReturnEmptyList() {
        when(setOps.members("debate:live:ids")).thenReturn(Set.of());

        var result = service.getFilteredLiveDebates(null, null, null, null);

        assertThat(result).isEmpty();
    }

    @Test
    void getFilteredLiveDebates_combinedFormatAndVisibility_shouldMatchBoth() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2", "3")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "ONE_VS_ONE", "INVITE_ONLY", ""),
                rawDebateMap("3", "TEAM", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_multiTagFilter_allMustMatch() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "science,tech,ai"),
                rawDebateMap("2", "ONE_VS_ONE", "PUBLIC", "science,politics")
        ));

        var result = service.getFilteredLiveDebates(null, null, List.of("science", "tech"), null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_caseInsensitiveSearch_shouldMatch() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, null, "test debate 1");

        assertThat(result).hasSize(1);
    }

    @Test
    void getFilteredLiveDebates_blankSearch_shouldMatchAll() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "TEAM", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, null, "   ");

        assertThat(result).hasSize(2);
    }

    @Test
    void getFilteredLiveDebates_emptyTagList_shouldMatchAll() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "science"),
                rawDebateMap("2", "TEAM", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, List.of(), null);

        assertThat(result).hasSize(2);
    }

    @Test
    void getFilteredLiveDebates_nullTitleWithSearch_shouldNotMatch() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1")));
        var map = rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "");
        map.put("title", null);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(map));

        var result = service.getFilteredLiveDebates(null, null, null, "debate");

        assertThat(result).isEmpty();
    }

    @Test
    void getFilteredLiveDebates_blankCachedTagsWithFilter_shouldNotMatch() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(null, null, List.of("science"), null);

        assertThat(result).isEmpty();
    }

    @Test
    void getFilteredLiveDebates_nullIds_shouldReturnEmptyList() {
        when(setOps.members("debate:live:ids")).thenReturn(null);

        var result = service.getFilteredLiveDebates(null, null, null, null);

        assertThat(result).isEmpty();
    }

    @Test
    void getFilteredLiveDebates_formatFREE_FOR_ALL_shouldMatch() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "FREE_FOR_ALL", "PUBLIC", ""),
                rawDebateMap("2", "ONE_VS_ONE", "PUBLIC", "")
        ));

        var result = service.getFilteredLiveDebates(DebateFormat.FREE_FOR_ALL, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getFilteredLiveDebates_allFiltersCombined_shouldMatchAllCriteria() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMapWithTitle("1", "AI Ethics Debate", "ONE_VS_ONE", "PUBLIC", "ai,tech"),
                rawDebateMapWithTitle("2", "AI Ethics Debate", "TEAM", "PUBLIC", "ai,tech")
        ));

        var result = service.getFilteredLiveDebates(DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, List.of("ai"), "ethics");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("1");
    }

    @Test
    void getLiveDebatesList_fiveDebates_shouldReturnAll() {
        setupFiveLiveDebateMocks();

        var result = service.getLiveDebatesList(null, null, null, null);

        assertThat(result).hasSize(5);
    }

    @Test
    void getLiveDebatesList_withFormatFilter_shouldReturnOnlyMatching() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2", "3")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "TEAM", "PUBLIC", ""),
                rawDebateMap("3", "ONE_VS_ONE", "PUBLIC", "")
        ));
        when(participantCacheService.isParticipantsCached(1)).thenReturn(true);
        when(participantCacheService.isParticipantsCached(3)).thenReturn(true);
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(5);
        when(participantCacheService.getCachedParticipantCount(3)).thenReturn(3);
        when(cacheMapper.toListResponse(any(CachedLiveDebate.class))).thenAnswer(inv -> {
            var c = inv.getArgument(0, CachedLiveDebate.class);
            return DebateListResponse.builder().debateId(Integer.parseInt(c.id())).participantCount(0).build();
        });

        var result = service.getLiveDebatesList(DebateFormat.ONE_VS_ONE, null, null, null);

        assertThat(result).hasSize(2);
    }

    @Test
    void getLiveDebatesList_participantNotCached_shouldReturnNullCount() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", "")
        ));
        when(participantCacheService.isParticipantsCached(1)).thenReturn(false);
        when(cacheMapper.toListResponse(any(CachedLiveDebate.class))).thenReturn(
                DebateListResponse.builder().debateId(1).participantCount(null).build());

        var result = service.getLiveDebatesList(null, null, null, null);

        assertThat(result.get(0).participantCount()).isNull();
    }

    @Test
    void getLiveDebatesList_shouldReturnAllDebatesWithoutPaging() {
        when(setOps.members("debate:live:ids")).thenReturn(new LinkedHashSet<>(List.of("1", "2")));
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                rawDebateMap("1", "ONE_VS_ONE", "PUBLIC", ""),
                rawDebateMap("2", "TEAM", "PUBLIC", "")
        ));
        when(participantCacheService.isParticipantsCached(anyInt())).thenReturn(true);
        when(participantCacheService.getCachedParticipantCount(anyInt())).thenReturn(0);
        when(cacheMapper.toListResponse(any(CachedLiveDebate.class))).thenAnswer(inv -> {
            var c = inv.getArgument(0, CachedLiveDebate.class);
            return DebateListResponse.builder().debateId(Integer.parseInt(c.id())).participantCount(0).build();
        });

        var result = service.getLiveDebatesList(null, null, null, null);

        assertThat(result).hasSize(2);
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

        assertThat(service.getAllCachedLiveDebateIds()).isEmpty();
    }

    @Test
    void invalidateDebate_withParticipants_shouldDelegateAndDelete() {
        service.invalidateDebate(1);

        verify(participantCacheService).invalidateParticipants(1);
        verify(voteCacheService).invalidateVotes(1);
        verify(redisTemplate).delete("debate:live:1");
        verify(setOps).remove("debate:live:ids", "1");
    }
}
