package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateParticipantCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private ZSetOperations<String, Object> zSetOps;

    private DebateParticipantCacheService service;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setDebateTtlSeconds(7200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForZSet()).thenReturn(zSetOps);
        service = new DebateParticipantCacheService(redisTemplate, redisProperties, userProfileCacheService);
    }

    private void setupFiveParticipantFilteredMocks() {
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20"); ids.add("30"); ids.add("40"); ids.add("50");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "FOR", "role", (Object) "MODERATOR", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "LEFT")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());
    }

    @Test
    void cacheParticipant_validParams_shouldPutAllAndExpire() {
        service.cacheParticipant(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");

        verify(hashOps).putAll(eq("debate:participant:1:100"), anyMap());
        verify(redisTemplate).expire(eq("debate:participant:1:100"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void addParticipantToSet_validParams_shouldZAddAndExpire() {
        service.addParticipantToSet(1, 100);

        verify(zSetOps).add(eq("debate:participants:1"), eq("100"), anyDouble());
        verify(redisTemplate).expire(eq("debate:participants:1"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void removeParticipant_validParams_shouldDeleteKeyAndZRem() {
        service.removeParticipant(1, 100);

        verify(redisTemplate).delete("debate:participant:1:100");
        verify(zSetOps).remove("debate:participants:1", "100");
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
    void isParticipantsCached_exists_shouldReturnTrue() {
        when(redisTemplate.hasKey("debate:participants:1")).thenReturn(true);

        assertThat(service.isParticipantsCached(1)).isTrue();
    }

    @Test
    void isParticipantsCached_notExists_shouldReturnFalse() {
        when(redisTemplate.hasKey("debate:participants:1")).thenReturn(false);

        assertThat(service.isParticipantsCached(1)).isFalse();
    }

    @Test
    void getCachedParticipantCount_withMembers_shouldReturnCount() {
        when(zSetOps.zCard("debate:participants:1")).thenReturn(5L);

        assertThat(service.getCachedParticipantCount(1)).isEqualTo(5);
    }

    @Test
    void getCachedParticipantCount_nullResult_shouldReturnZero() {
        when(zSetOps.zCard("debate:participants:1")).thenReturn(null);

        assertThat(service.getCachedParticipantCount(1)).isZero();
    }

    @Test
    void getCachedParticipant_found_shouldReturnFromHash() {
        when(hashOps.entries("debate:participant:1:10")).thenReturn(
                Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED"));

        var result = service.getCachedParticipant(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.side()).isEqualTo("FOR");
        assertThat(result.role()).isEqualTo("PARTICIPANT");
        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void getCachedParticipant_notFound_shouldReturnNull() {
        when(hashOps.entries("debate:participant:1:10")).thenReturn(Map.of());

        var result = service.getCachedParticipant(1, 10);

        assertThat(result).isNull();
    }

    @Test
    void getCachedParticipantIds_withMembers_shouldReturnIntegerList() {
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);

        var result = service.getCachedParticipantIds(1);

        assertThat(result).containsExactly(10, 20);
    }

    @Test
    void getCachedParticipantIds_emptySet_shouldReturnEmptyList() {
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(Set.of());

        assertThat(service.getCachedParticipantIds(1)).isEmpty();
    }

    @Test
    void getLiveParticipants_unfiltered_shouldUseZRangeDirectly() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(2L);
        var pageIds = new LinkedHashSet<Object>();
        pageIds.add("10"); pageIds.add("20");
        when(zSetOps.range("debate:participants:1", 0, 9)).thenReturn(pageIds);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));

        var profile10 = CachedUserProfile.builder().userId(10).firstName("John").lastName("Doe").username("john").profilePictureId(null).build();
        var profile20 = CachedUserProfile.builder().userId(20).firstName("Jane").lastName("Smith").username("jane").profilePictureId(null).build();
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class)))
                .thenReturn(Map.of(10, profile10, 20, profile20));

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        verify(zSetOps).zCard("debate:participants:1");
        verify(zSetOps).range("debate:participants:1", 0, 9);
    }

    @Test
    void getLiveParticipants_unfiltered_page2_beyondTotal_shouldReturnEmpty() {
        var pageable = PageRequest.of(1, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(5L);
        when(zSetOps.range("debate:participants:1", 10, 19)).thenReturn(Set.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(5);
    }

    @Test
    void getLiveParticipants_unfiltered_zCardZero_shouldReturnEmptyPage() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(0L);

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getLiveParticipants_unfiltered_nullCached_shouldSkip() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(2L);
        var pageIds = new LinkedHashSet<Object>();
        pageIds.add("10"); pageIds.add("20");
        when(zSetOps.range("debate:participants:1", 0, 9)).thenReturn(pageIds);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of()
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void getLiveParticipants_unfiltered_noProfile_shouldStillIncludeWithNullFields() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(1L);
        var pageIds = new LinkedHashSet<Object>();
        pageIds.add("10");
        when(zSetOps.range("debate:participants:1", 0, 9)).thenReturn(pageIds);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).user().firstName()).isNull();
    }

    @Test
    void getLiveParticipants_unfiltered_withProfile_shouldPopulateUserInfo() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(1L);
        var pageIds = new LinkedHashSet<Object>();
        pageIds.add("10");
        when(zSetOps.range("debate:participants:1", 0, 9)).thenReturn(pageIds);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        var profile = CachedUserProfile.builder().userId(10).firstName("Alice").lastName("Smith").username("alice").profilePictureId("pp-10").build();
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of(10, profile));

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).user().firstName()).isEqualTo("Alice");
    }

    @Test
    void getLiveParticipants_withStatusFilter_shouldReturnOnlyAccepted() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "KICKED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getLiveParticipants_withRoleFilter_shouldReturnOnlyModerators() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "MODERATOR", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, ParticipantRole.MODERATOR, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).role()).isEqualTo("MODERATOR");
    }

    @Test
    void getLiveParticipants_withSideFilter_shouldReturnOnlyFor() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, ParticipantSide.FOR, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void getLiveParticipants_withCombinedFilters_shouldReturnMatching() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20"); ids.add("30");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "KICKED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, ParticipantSide.FOR, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
        assertThat(result.getContent().get(0).status()).isEqualTo("ACCEPTED");
    }

    @Test
    void getLiveParticipants_allThreeFiltersCombined_shouldMatchExactly() {
        var pageable = PageRequest.of(0, 10);
        setupFiveParticipantFilteredMocks();

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, ParticipantRole.PARTICIPANT, ParticipantSide.FOR, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).allSatisfy(p -> {
            assertThat(p.side()).isEqualTo("FOR");
            assertThat(p.role()).isEqualTo("PARTICIPANT");
            assertThat(p.status()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void getLiveParticipants_sideOBSERVER_shouldMatchOnlyObservers() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "OBSERVER", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, ParticipantSide.OBSERVER, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("OBSERVER");
    }

    @Test
    void getLiveParticipants_statusINVITED_shouldMatchOnlyInvited() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "INVITED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.INVITED, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).status()).isEqualTo("INVITED");
    }

    @Test
    void getLiveParticipants_statusDECLINED_shouldMatchOnlyDeclined() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "DECLINED"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.DECLINED, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).status()).isEqualTo("DECLINED");
    }

    @Test
    void getLiveParticipants_statusLEFT_shouldMatchOnlyLeft() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "LEFT"),
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.LEFT, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).status()).isEqualTo("LEFT");
    }

    @Test
    void getLiveParticipants_roleCREATOR_shouldMatchOnlyCreators() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "CREATOR", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, ParticipantRole.CREATOR, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).role()).isEqualTo("CREATOR");
    }

    @Test
    void getLiveParticipants_roleMODERATOR_shouldMatchOnlyModerators() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "OBSERVER", "role", (Object) "MODERATOR", "status", (Object) "ACCEPTED"),
                Map.of("side", (Object) "OBSERVER", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, ParticipantRole.MODERATOR, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).role()).isEqualTo("MODERATOR");
    }

    @Test
    void getLiveParticipants_fiveParticipantsTwoMatchFilter_page0Size1_shouldReturnOne() {
        setupFiveParticipantFilteredMocks();

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, ParticipantRole.PARTICIPANT, ParticipantSide.FOR, PageRequest.of(0, 1));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void getLiveParticipants_fiveParticipantsTwoMatchFilter_page1Size1_shouldReturnOne() {
        setupFiveParticipantFilteredMocks();

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, ParticipantRole.PARTICIPANT, ParticipantSide.FOR, PageRequest.of(1, 1));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void getLiveParticipants_fiveParticipantsTwoMatchFilter_page2Size1_shouldReturnEmpty() {
        setupFiveParticipantFilteredMocks();

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, ParticipantRole.PARTICIPANT, ParticipantSide.FOR, PageRequest.of(2, 1));

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getLiveParticipants_unfiltered_nullCachedParticipant_shouldSkip() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(2L);
        var pageIds = new LinkedHashSet<Object>();
        pageIds.add("10"); pageIds.add("20");
        when(zSetOps.range("debate:participants:1", 0, 9)).thenReturn(pageIds);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED"),
                Map.of()
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void getLiveParticipants_filteredNoProfile_shouldStillIncludeWithNullFields() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "ACCEPTED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).user().firstName()).isNull();
    }

    @Test
    void getLiveParticipants_allDeclined_emptyResult() {
        var pageable = PageRequest.of(0, 10);
        var ids = new LinkedHashSet<Object>();
        ids.add("10"); ids.add("20");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                Map.of("side", (Object) "FOR", "role", (Object) "PARTICIPANT", "status", (Object) "DECLINED"),
                Map.of("side", (Object) "AGAINST", "role", (Object) "PARTICIPANT", "status", (Object) "DECLINED")
        ));
        when(userProfileCacheService.getOrLoadBatch(any(LinkedHashSet.class))).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getLiveParticipants_noParticipants_shouldReturnEmptyPage() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.zCard("debate:participants:1")).thenReturn(0L);

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getLiveParticipants_filteredNoParticipants_shouldReturnEmptyPage() {
        var pageable = PageRequest.of(0, 10);
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(Set.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void invalidateParticipants_withIds_shouldBulkDelete() {
        var ids = new LinkedHashSet<Object>();
        ids.add("100"); ids.add("200");
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(ids);

        service.invalidateParticipants(1);

        var expectedKeys = List.of("debate:participant:1:100", "debate:participant:1:200", "debate:participants:1");
        verify(redisTemplate).delete(expectedKeys);
    }

    @Test
    void invalidateParticipants_emptySet_shouldDeleteOnlyIdsKey() {
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(Set.of());

        service.invalidateParticipants(1);

        verify(redisTemplate).delete(List.of("debate:participants:1"));
    }
}
