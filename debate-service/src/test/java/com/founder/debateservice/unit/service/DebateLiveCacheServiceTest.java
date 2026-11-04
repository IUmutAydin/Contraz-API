package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.repository.redis.LiveDebateQueryRepository;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateLiveCacheServiceTest {

    @Mock private LiveDebateRedisRepository liveDebateRepository;
    @Mock private LiveDebateQueryRepository liveDebateQueryRepository;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;
    @Mock private DebateMvpVoteCacheService mvpVoteCacheService;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private CacheMapper cacheMapper;

    private DebateLiveCacheService service;

    @BeforeEach
    void setUp() {
        service = new DebateLiveCacheService(liveDebateRepository, liveDebateQueryRepository,
                participantCacheService, voteCacheService, mvpVoteCacheService,
                userProfileCacheService, cacheMapper);
    }

    private LiveDebateDocument createDoc(Integer id, String title, String format, String visibility, List<String> tags) {
        return LiveDebateDocument.builder()
                .id(id)
                .title(title)
                .status("LIVE")
                .format(format)
                .visibility(visibility)
                .tags(tags)
                .creatorId(100)
                .build();
    }

    private DebateListResponse createListResponse(Integer debateId, Integer participantCount) {
        return DebateListResponse.builder()
                .debateId(debateId)
                .participantCount(participantCount)
                .build();
    }

    private CachedUserProfileDocument createProfile(Integer userId) {
        return CachedUserProfileDocument.builder()
                .userId(userId)
                .firstName("John")
                .lastName("Doe")
                .username("johndoe")
                .build();
    }

    @Test
    void cacheLiveDebate_validDocument_shouldSaveViaRepository() {
        var doc = createDoc(1, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of());

        service.cacheLiveDebate(doc);

        verify(liveDebateRepository).save(doc);
    }

    @Test
    void updateLiveDebate_existingDocument_shouldUpdateAndSave() {
        var existing = createDoc(1, "Existing", "ONE_VS_ONE", "PUBLIC", List.of());
        var event = new DebateUpdatedEvent(1, "Title", "desc", 100, Instant.now(), "LIVE",
                "ONE_VS_ONE", "PUBLIC", "en", 200, null, 60, null, null, false,
                null, null, null, 20);
        when(liveDebateRepository.findById(1)).thenReturn(Optional.of(existing));

        service.updateLiveDebate(event);

        verify(cacheMapper).updateLiveDebateDocument(event, existing);
        verify(liveDebateRepository).save(existing);
        verify(cacheMapper, never()).toLiveDebateDocument(any(DebateUpdatedEvent.class));
    }

    @Test
    void updateLiveDebate_missingDocument_shouldCreateFromEvent() {
        var event = new DebateUpdatedEvent(9, "Title", "desc", 100, Instant.now(), "LIVE",
                "ONE_VS_ONE", "PUBLIC", "en", 200, null, 60, null, null, false,
                null, null, null, 20);
        var doc = createDoc(9, "New", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateRepository.findById(9)).thenReturn(Optional.empty());
        when(cacheMapper.toLiveDebateDocument(event)).thenReturn(doc);

        service.updateLiveDebate(event);

        verify(liveDebateRepository).save(doc);
        verify(cacheMapper, never()).updateLiveDebateDocument(any(), any());
    }

    @Test
    void updateClubSnapshot_updatesMatchingLiveDebateDocuments() {
        var first = createDoc(1, "First", "ONE_VS_ONE", "PUBLIC", List.of());
        var second = createDoc(2, "Second", "TEAM", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByClubId(7)).thenReturn(List.of(first, second));

        service.updateClubSnapshot(7, "Updated Club", "banner-ref");

        assertThat(first.getClubTitle()).isEqualTo("Updated Club");
        assertThat(first.getClubBannerRef()).isEqualTo("banner-ref");
        assertThat(second.getClubTitle()).isEqualTo("Updated Club");
        assertThat(second.getClubBannerRef()).isEqualTo("banner-ref");
        verify(liveDebateRepository).save(first);
        verify(liveDebateRepository).save(second);
    }

    @Test
    void isDebateCached_shouldCheckExistsById() {
        when(liveDebateRepository.existsById(1)).thenReturn(true);

        assertThat(service.isDebateCached(1)).isTrue();
    }

    @Test
    void isDebateCached_notExists_shouldReturnFalse() {
        when(liveDebateRepository.existsById(99)).thenReturn(false);

        assertThat(service.isDebateCached(99)).isFalse();
    }

    @Test
    void getLiveDebatesList_noFilters_shouldReturnAll() {
        var doc1 = createDoc(1, "Debate One", "ONE_VS_ONE", "PUBLIC", List.of());
        var doc2 = createDoc(2, "Debate Two", "TEAM", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(null, null, null, null, Set.of())).thenReturn(List.of(doc1, doc2));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(5);
        when(participantCacheService.getCachedParticipantCount(2)).thenReturn(0);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(3);
        when(participantCacheService.getCachedSideCount(2)).thenReturn(0);
        when(cacheMapper.toListResponse(eq(doc1), any())).thenReturn(createListResponse(1, null));
        when(cacheMapper.toListResponse(eq(doc2), any())).thenReturn(createListResponse(2, null));

        var result = service.getLiveDebatesList(null, null, null, null, Set.of());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).participantCount()).isEqualTo(5);
        assertThat(result.get(0).sideCount()).isEqualTo(3);
        assertThat(result.get(1).participantCount()).isNull();
        assertThat(result.get(1).sideCount()).isNull();
    }

    @Test
    void getLiveDebatesList_formatFilter_shouldDelegateToQueryRepo() {
        var doc = createDoc(1, "Debate One", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(DebateFormat.ONE_VS_ONE, null, null, null, Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(3);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(2);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(DebateFormat.ONE_VS_ONE, null, null, null, Set.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).debateId()).isEqualTo(1);
        assertThat(result.get(0).participantCount()).isEqualTo(3);
        assertThat(result.get(0).sideCount()).isEqualTo(2);
    }

    @Test
    void getLiveDebatesList_visibilityFilter_shouldDelegateToQueryRepo() {
        var doc = createDoc(1, "Debate One", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(null, DebateVisibility.PUBLIC, null, null, Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(0);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(0);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(null, DebateVisibility.PUBLIC, null, null, Set.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantCount()).isNull();
        assertThat(result.get(0).sideCount()).isNull();
    }

    @Test
    void getLiveDebatesList_tagFilter_shouldDelegateToQueryRepo() {
        var tags = List.of("science", "tech");
        var doc = createDoc(1, "Science Debate", "ONE_VS_ONE", "PUBLIC", tags);
        when(liveDebateQueryRepository.findByFilters(null, null, tags, null, Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(10);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(6);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(null, null, tags, null, Set.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantCount()).isEqualTo(10);
        assertThat(result.get(0).sideCount()).isEqualTo(6);
    }

    @Test
    void getLiveDebatesList_searchFilter_shouldDelegateToQueryRepo() {
        var doc = createDoc(1, "AI Ethics Debate", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(null, null, null, "ethics", Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(2);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(1);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(null, null, null, "ethics", Set.of());

        assertThat(result).hasSize(1);
    }

    @Test
    void getLiveDebatesList_emptyResult_shouldReturnEmptyList() {
        when(liveDebateQueryRepository.findByFilters(null, null, null, null, Set.of()))
                .thenReturn(List.of());

        var result = service.getLiveDebatesList(null, null, null, null, Set.of());

        assertThat(result).isEmpty();
        verify(cacheMapper, never()).toListResponse(any(), any());
    }

    @Test
    void getLiveDebatesList_combinedFilters_shouldDelegateToQueryRepo() {
        var tags = List.of("ai");
        var doc = createDoc(1, "AI Ethics", "ONE_VS_ONE", "PUBLIC", tags);
        when(liveDebateQueryRepository.findByFilters(DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, tags, "ethics", Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(7);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(4);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, tags, "ethics", Set.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantCount()).isEqualTo(7);
        assertThat(result.get(0).sideCount()).isEqualTo(4);
    }

    @Test
    void getLiveDebatesList_participantCountZero_shouldReturnNullCount() {
        var doc = createDoc(1, "Test", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(null, null, null, null, Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class)))
                .thenReturn(Map.of(100, createProfile(100)));
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(0);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(0);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(null, null, null, null, Set.of());

        assertThat(result.get(0).participantCount()).isNull();
        assertThat(result.get(0).sideCount()).isNull();
    }

    @Test
    void getLiveDebatesList_missingProfile_shouldStillMapCreatorWithNulls() {
        var doc = createDoc(1, "Test", "ONE_VS_ONE", "PUBLIC", List.of());
        when(liveDebateQueryRepository.findByFilters(null, null, null, null, Set.of()))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any(Set.class))).thenReturn(Map.of());
        when(participantCacheService.getCachedParticipantCount(1)).thenReturn(0);
        when(participantCacheService.getCachedSideCount(1)).thenReturn(0);
        when(cacheMapper.toListResponse(eq(doc), any())).thenReturn(createListResponse(1, null));

        var result = service.getLiveDebatesList(null, null, null, null, Set.of());

        assertThat(result).hasSize(1);
    }

    @Test
    void getAllCachedLiveDebateIds_withData_shouldReturnIntegerList() {
        when(liveDebateQueryRepository.findAllIds()).thenReturn(List.of(1, 2, 3));

        var result = service.getAllCachedLiveDebateIds();

        assertThat(result).containsExactly(1, 2, 3);
    }

    @Test
    void getAllCachedLiveDebateIds_empty_shouldReturnEmptyList() {
        when(liveDebateQueryRepository.findAllIds()).thenReturn(List.of());

        assertThat(service.getAllCachedLiveDebateIds()).isEmpty();
    }

    @Test
    void invalidateDebate_shouldDelegateAndDelete() {
        service.invalidateDebate(1);

        verify(participantCacheService).invalidateParticipants(1);
        verify(voteCacheService).invalidateVotes(1);
        verify(mvpVoteCacheService).invalidateMvpVotes(1);
        verify(liveDebateRepository).deleteById(1);
    }
}
