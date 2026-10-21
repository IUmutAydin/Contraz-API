package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.repository.redis.LiveParticipantQueryRepository;
import com.founder.debateservice.repository.redis.LiveParticipantRedisRepository;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateParticipantCacheServiceTest {

    @Mock private LiveParticipantRedisRepository participantRepository;
    @Mock private LiveParticipantQueryRepository participantQueryRepository;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private CacheMapper cacheMapper;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ZSetOperations<String, Object> zSetOps;

    private DebateParticipantCacheService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOps);
        service = new DebateParticipantCacheService(participantRepository, participantQueryRepository,
                userProfileCacheService, cacheMapper, redisTemplate);
    }

    private LiveParticipantDocument createParticipantDoc(Integer debateId, Integer userId, String side, String role, String status) {
        return LiveParticipantDocument.builder()
                .id(debateId + ":" + userId)
                .debateId(debateId)
                .userId(userId)
                .side(side)
                .role(role)
                .status(status)
                .build();
    }

    @Test
    void cacheParticipant_newParticipant_shouldCreateViaMapperAndSave() {
        when(participantRepository.findById("1:100")).thenReturn(Optional.empty());
        var newDoc = createParticipantDoc(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");
        when(cacheMapper.toLiveParticipantDocument(1, 100, "FOR", "PARTICIPANT", "ACCEPTED")).thenReturn(newDoc);

        service.cacheParticipant(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");

        verify(participantRepository).save(newDoc);
    }

    @Test
    void cacheParticipant_cacheMissWithIncompleteState_shouldNotCreateDocument() {
        when(participantRepository.findById("1:100")).thenReturn(Optional.empty());

        service.cacheParticipant(1, 100, "FOR", null, "ACCEPTED");

        verify(cacheMapper, never()).toLiveParticipantDocument(any(), any(), any(), any(), any());
        verify(participantRepository, never()).save(any());
    }

    @Test
    void cacheParticipant_existingIncompleteState_shouldRemoveDocument() {
        var existing = createParticipantDoc(1, 100, null, "PARTICIPANT", "ACCEPTED");
        when(participantRepository.findById("1:100")).thenReturn(Optional.of(existing));

        service.cacheParticipant(1, 100, null, "MODERATOR", null);

        verify(participantRepository).deleteById("1:100");
        verify(participantRepository, never()).save(any());
    }

    @Test
    void cacheParticipant_existingWithNullSide_shouldUpdateOnlyProvidedFields() {
        var existing = createParticipantDoc(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantRepository.findById("1:100")).thenReturn(Optional.of(existing));

        service.cacheParticipant(1, 100, null, "MODERATOR", null);

        verify(participantRepository).save(existing);
        assertThat(existing.getSide()).isEqualTo("FOR");
        assertThat(existing.getRole()).isEqualTo("MODERATOR");
        assertThat(existing.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void cacheParticipant_existingUpdateAllFields_shouldOverwrite() {
        var existing = createParticipantDoc(1, 100, "FOR", "PARTICIPANT", "INVITED");
        when(participantRepository.findById("1:100")).thenReturn(Optional.of(existing));

        service.cacheParticipant(1, 100, "AGAINST", "CREATOR", "ACCEPTED");

        verify(participantRepository).save(existing);
        assertThat(existing.getSide()).isEqualTo("AGAINST");
        assertThat(existing.getRole()).isEqualTo("CREATOR");
        assertThat(existing.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void addParticipantToSet_shouldZAddWithTimestamp() {
        service.addParticipantToSet(1, 100);

        verify(zSetOps).add(eq("debate:participants:1"), eq("100"), anyDouble());
    }

    @Test
    void removeParticipant_shouldDeleteDocAndRemoveFromZSet() {
        service.removeParticipant(1, 100);

        verify(participantRepository).deleteById("1:100");
        verify(zSetOps).remove("debate:participants:1", "100");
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
    void getLiveParticipants_noFilter_shouldDelegateToQueryRepo() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc1 = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc2 = createParticipantDoc(1, 20, "AGAINST", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, null)).thenReturn(List.of(doc1, doc2));

        var profile10 = CachedUserProfileDocument.builder().userId(10).firstName("John").lastName("Doe").username("john").profilePictureId(null).build();
        var profile20 = CachedUserProfileDocument.builder().userId(20).firstName("Jane").lastName("Smith").username("jane").profilePictureId(null).build();
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of(10, profile10, 20, profile20));

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent().get(0).user().userId()).isEqualTo(10);
        assertThat(result.getContent().get(1).user().userId()).isEqualTo(20);
    }

    @Test
    void getLiveParticipants_withStatusFilter_shouldReturnOnlyMatching() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc1 = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc2 = createParticipantDoc(1, 20, "AGAINST", "PARTICIPANT", "KICKED");
        when(participantQueryRepository.findByFilters(1, ParticipantStatus.ACCEPTED, null, null))
                .thenReturn(List.of(doc1));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, ParticipantStatus.ACCEPTED, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).status()).isEqualTo("ACCEPTED");
    }

    @Test
    void getLiveParticipants_withRoleFilter_shouldReturnOnlyMatching() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc1 = createParticipantDoc(1, 10, "FOR", "MODERATOR", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, List.of(ParticipantRole.MODERATOR), null))
                .thenReturn(List.of(doc1));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, List.of(ParticipantRole.MODERATOR), null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).role()).isEqualTo("MODERATOR");
    }

    @Test
    void getLiveParticipants_withSideFilter_shouldReturnOnlyMatching() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc1 = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, ParticipantSide.FOR))
                .thenReturn(List.of(doc1));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, ParticipantSide.FOR, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void getLiveParticipants_emptyResult_shouldReturnEmptyPage() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        when(participantQueryRepository.findByFilters(1, null, null, null)).thenReturn(List.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(userProfileCacheService, never()).getOrLoadBatch(any());
    }

    @Test
    void getLiveParticipants_noProfile_shouldStillIncludeWithNullFields() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, null)).thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).user().firstName()).isNull();
        assertThat(result.getContent().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void getLiveParticipants_withProfile_shouldPopulateUserInfo() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, null)).thenReturn(List.of(doc));
        var profile = CachedUserProfileDocument.builder().userId(10).firstName("Alice").lastName("Smith").username("alice").profilePictureId("pp-10").build();
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of(10, profile));

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).user().firstName()).isEqualTo("Alice");
    }

    @Test
    void getLiveParticipants_sideOBSERVER_shouldMatchOnlyObservers() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        var doc = createParticipantDoc(1, 10, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, ParticipantSide.OBSERVER))
                .thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, ParticipantSide.OBSERVER, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).side()).isEqualTo("OBSERVER");
    }

    @Test
    void getLiveParticipants_pagination_shouldSliceResults() {
        var pageable = org.springframework.data.domain.PageRequest.of(0, 2);
        var doc1 = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc2 = createParticipantDoc(1, 20, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc3 = createParticipantDoc(1, 30, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, null))
                .thenReturn(List.of(doc1, doc2, doc3));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
    }

    @Test
    void getLiveParticipants_page2_shouldReturnRemaining() {
        var pageable = org.springframework.data.domain.PageRequest.of(1, 2);
        var doc1 = createParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc2 = createParticipantDoc(1, 20, "FOR", "PARTICIPANT", "ACCEPTED");
        var doc3 = createParticipantDoc(1, 30, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantQueryRepository.findByFilters(1, null, null, null))
                .thenReturn(List.of(doc1, doc2, doc3));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());

        var result = service.getLiveParticipants(1, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
    }

    @Test
    void invalidateParticipants_withIds_shouldDeleteAllDocsAndZSetKey() {
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(java.util.Set.of("100", "200"));

        service.invalidateParticipants(1);

        verify(participantRepository).deleteById("1:100");
        verify(participantRepository).deleteById("1:200");
        verify(redisTemplate).delete("debate:participants:1");
    }

    @Test
    void invalidateParticipants_emptySet_shouldDeleteOnlyZSetKey() {
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(java.util.Set.of());

        service.invalidateParticipants(1);

        verify(participantRepository, never()).deleteById(any());
        verify(redisTemplate).delete("debate:participants:1");
    }

    @Test
    void invalidateParticipants_nullRange_shouldDeleteOnlyZSetKey() {
        when(zSetOps.range("debate:participants:1", 0, -1)).thenReturn(null);

        service.invalidateParticipants(1);

        verify(participantRepository, never()).deleteById(any());
        verify(redisTemplate).delete("debate:participants:1");
    }
}
