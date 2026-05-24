package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.redis.CachedPresenceDocument;
import com.founder.debateapp.repository.redis.PresenceRedisRepository;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.PresenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceServiceTest {

    @Mock
    private PresenceRedisRepository presenceRedisRepository;

    @Mock
    private DebateParticipantCacheService participantCacheService;

    @InjectMocks
    private PresenceService service;

    @Test
    void heartbeat_withDebateId_shouldSaveDocument() {
        service.heartbeat(1, 42);

        var captor = ArgumentCaptor.forClass(CachedPresenceDocument.class);
        verify(presenceRedisRepository).save(captor.capture());
        var doc = captor.getValue();
        assertThat(doc.getUserId()).isEqualTo(1);
        assertThat(doc.getStatus()).isEqualTo("ONLINE");
        assertThat(doc.getCurrentDebate()).isEqualTo(42);
        assertThat(doc.getLastSeen()).isNotNull();
    }

    @Test
    void heartbeat_nullDebateId_shouldSaveWithNullDebate() {
        service.heartbeat(1, null);

        var captor = ArgumentCaptor.forClass(CachedPresenceDocument.class);
        verify(presenceRedisRepository).save(captor.capture());
        var doc = captor.getValue();
        assertThat(doc.getUserId()).isEqualTo(1);
        assertThat(doc.getStatus()).isEqualTo("ONLINE");
        assertThat(doc.getCurrentDebate()).isNull();
    }

    @Test
    void getOnlineUserIds_withUsers_shouldReturnIds() {
        var doc1 = CachedPresenceDocument.builder().userId(1).status("ONLINE").build();
        var doc2 = CachedPresenceDocument.builder().userId(2).status("ONLINE").build();
        var doc3 = CachedPresenceDocument.builder().userId(3).status("ONLINE").build();
        when(presenceRedisRepository.findAll()).thenReturn(List.of(doc1, doc2, doc3));

        var result = service.getOnlineUserIds();

        assertThat(result).containsExactly(1, 2, 3);
    }

    @Test
    void getOnlineUserIds_empty_shouldReturnEmptyList() {
        when(presenceRedisRepository.findAll()).thenReturn(List.of());

        var result = service.getOnlineUserIds();

        assertThat(result).isEmpty();
    }

    @Test
    void setOnline_shouldSaveDocumentWithOnlineStatus() {
        service.setOnline(1, 42);
        var captor = ArgumentCaptor.forClass(CachedPresenceDocument.class);
        verify(presenceRedisRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(1);
        assertThat(captor.getValue().getStatus()).isEqualTo("ONLINE");
        assertThat(captor.getValue().getCurrentDebate()).isEqualTo(42);
    }

    @Test
    void setOffline_userFound_shouldUpdateStatusToOffline() {
        var doc = CachedPresenceDocument.builder().userId(1).status("ONLINE").currentDebate(42).build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        service.setOffline(1);

        assertThat(doc.getStatus()).isEqualTo("OFFLINE");
        verify(presenceRedisRepository).save(doc);
    }

    @Test
    void setOffline_userNotFound_shouldDoNothing() {
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.empty());

        service.setOffline(1);

        verify(presenceRedisRepository, never()).save(any());
    }

    @Test
    void isOnline_userOnline_shouldReturnTrue() {
        var doc = CachedPresenceDocument.builder().userId(1).status("ONLINE").build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.isOnline(1)).isTrue();
    }

    @Test
    void isOnline_userOffline_shouldReturnFalse() {
        var doc = CachedPresenceDocument.builder().userId(1).status("OFFLINE").build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.isOnline(1)).isFalse();
    }

    @Test
    void isOnline_userNotFound_shouldReturnFalse() {
        when(presenceRedisRepository.findById(99)).thenReturn(Optional.empty());

        assertThat(service.isOnline(99)).isFalse();
    }

    @Test
    void getCurrentDebate_userFound_shouldReturnDebateId() {
        var doc = CachedPresenceDocument.builder().userId(1).currentDebate(42).build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.getCurrentDebate(1)).isEqualTo(42);
    }

    @Test
    void getCurrentDebate_userNotFound_shouldReturnNull() {
        when(presenceRedisRepository.findById(99)).thenReturn(Optional.empty());

        assertThat(service.getCurrentDebate(99)).isNull();
    }

    @Test
    void getOnlineCreatorOrModeratorIds_withOnlineMods_shouldReturnOnlyOnline() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(10, 20, 30));
        var doc10 = CachedPresenceDocument.builder().userId(10).status("ONLINE").build();
        var doc20 = CachedPresenceDocument.builder().userId(20).status("OFFLINE").build();
        var doc30 = CachedPresenceDocument.builder().userId(30).status("ONLINE").build();
        when(presenceRedisRepository.findById(10)).thenReturn(Optional.of(doc10));
        when(presenceRedisRepository.findById(20)).thenReturn(Optional.of(doc20));
        when(presenceRedisRepository.findById(30)).thenReturn(Optional.of(doc30));

        var result = service.getOnlineCreatorOrModeratorIds(1);

        assertThat(result).containsExactly(10, 30);
    }

    @Test
    void getOnlineCreatorOrModeratorIds_noMods_shouldReturnEmpty() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of());

        assertThat(service.getOnlineCreatorOrModeratorIds(1)).isEmpty();
    }

    @Test
    void getOnlineCreatorOrModeratorIds_allOffline_shouldReturnEmpty() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(10, 20));
        var doc10 = CachedPresenceDocument.builder().userId(10).status("OFFLINE").build();
        var doc20 = CachedPresenceDocument.builder().userId(20).status("OFFLINE").build();
        when(presenceRedisRepository.findById(10)).thenReturn(Optional.of(doc10));
        when(presenceRedisRepository.findById(20)).thenReturn(Optional.of(doc20));

        assertThat(service.getOnlineCreatorOrModeratorIds(1)).isEmpty();
    }

    @Test
    void clearAllPresence_shouldDeleteAll() {
        service.clearAllPresence();

        verify(presenceRedisRepository).deleteAll();
    }
}
