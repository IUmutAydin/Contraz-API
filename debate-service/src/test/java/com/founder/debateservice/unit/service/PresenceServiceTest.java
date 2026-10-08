package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.presence.PresenceUserResponse;
import com.founder.debateservice.mapper.presence.PresenceMapper;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.PresenceRedisRepository;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
    private ParticipantService participantService;

    @Mock
    private UserProfileCacheService userProfileCacheService;

    @Mock
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Spy
    private PresenceMapper presenceMapper = new PresenceMapper() {};

    @InjectMocks
    private PresenceService service;

    @Test
    void getOnlineUsers_withUsers_shouldReturnEnrichedResponse() {
        var doc1 = CachedPresenceDocument.builder().userId(1).status("ONLINE").currentDebate(10).build();
        var doc2 = CachedPresenceDocument.builder().userId(2).status("ONLINE").currentDebate(null).build();
        when(presenceRedisRepository.findByStatus("ONLINE")).thenReturn(List.of(doc1, doc2));

        var profile1 = CachedUserProfileDocument.builder().userId(1).firstName("Alice").lastName("Smith").username("alice").profilePictureId("p1").build();
        var profile2 = CachedUserProfileDocument.builder().userId(2).firstName("Bob").lastName("Jones").username("bob").profilePictureId(null).build();
        when(userProfileCacheService.getOrLoadBatch(Set.of(1, 2))).thenReturn(Map.of(1, profile1, 2, profile2));

        var debate = LiveDebateDocument.builder().id(10).title("Test Debate").build();
        when(liveDebateRedisRepository.findAllById(Set.of(10))).thenReturn(List.of(debate));

        var result = service.getOnlineUsers();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).userId()).isEqualTo(1);
        assertThat(result.get(0).firstName()).isEqualTo("Alice");
        assertThat(result.get(0).debateId()).isEqualTo(10);
        assertThat(result.get(0).debateTitle()).isEqualTo("Test Debate");
        assertThat(result.get(1).userId()).isEqualTo(2);
        assertThat(result.get(1).firstName()).isEqualTo("Bob");
        assertThat(result.get(1).debateId()).isNull();
        assertThat(result.get(1).debateTitle()).isNull();
    }

    @Test
    void getOnlineUsers_empty_shouldReturnEmptyList() {
        when(presenceRedisRepository.findByStatus("ONLINE")).thenReturn(List.of());

        var result = service.getOnlineUsers();

        assertThat(result).isEmpty();
    }

    @Test
    void getOnlineUsers_noProfile_shouldReturnNullFields() {
        var doc = CachedPresenceDocument.builder().userId(99).status("ONLINE").currentDebate(null).build();
        when(presenceRedisRepository.findByStatus("ONLINE")).thenReturn(List.of(doc));
        when(userProfileCacheService.getOrLoadBatch(Set.of(99))).thenReturn(Map.of());

        var result = service.getOnlineUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).userId()).isEqualTo(99);
        assertThat(result.get(0).firstName()).isNull();
        assertThat(result.get(0).lastName()).isNull();
        assertThat(result.get(0).userName()).isNull();
    }

    @Test
    void getOnlineUsers_noCurrentDebate_shouldHaveNullDebateFields() {
        var doc = CachedPresenceDocument.builder().userId(5).status("ONLINE").currentDebate(null).build();
        when(presenceRedisRepository.findByStatus("ONLINE")).thenReturn(List.of(doc));
        var profile = CachedUserProfileDocument.builder().userId(5).firstName("Charlie").lastName("Brown").username("charlie").build();
        when(userProfileCacheService.getOrLoadBatch(Set.of(5))).thenReturn(Map.of(5, profile));

        var result = service.getOnlineUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).userId()).isEqualTo(5);
        assertThat(result.get(0).firstName()).isEqualTo("Charlie");
        assertThat(result.get(0).debateId()).isNull();
        assertThat(result.get(0).debateTitle()).isNull();
    }

    @Test
    void setOnline_shouldSaveDocumentWithOnlineStatus() {
        service.setOnline(1, 42, "session-1");
        var captor = ArgumentCaptor.forClass(CachedPresenceDocument.class);
        verify(presenceRedisRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(1);
        assertThat(captor.getValue().getStatus()).isEqualTo("ONLINE");
        assertThat(captor.getValue().getCurrentDebate()).isEqualTo(42);
        assertThat(captor.getValue().getSessionId()).isEqualTo("session-1");
    }

    @Test
    void setOffline_userNotFound_shouldDoNothing() {
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.empty());

        var result = service.setOffline(1, "session-1");

        assertThat(result).isEmpty();
        verify(presenceRedisRepository, never()).save(any());
    }

    @Test
    void setOffline_matchingSession_shouldSetOffline() {
        var doc = CachedPresenceDocument.builder()
                .userId(1)
                .status("ONLINE")
                .currentDebate(42)
                .sessionId("session-1")
                .build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        var result = service.setOffline(1, "session-1");

        assertThat(result).contains(doc);
        assertThat(doc.getStatus()).isEqualTo("OFFLINE");
        verify(presenceRedisRepository).save(doc);
    }

    @Test
    void setOffline_differentSession_shouldIgnoreDisconnect() {
        var doc = CachedPresenceDocument.builder()
                .userId(1)
                .status("ONLINE")
                .currentDebate(42)
                .sessionId("session-current")
                .build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        var result = service.setOffline(1, "session-old");

        assertThat(result).isEmpty();
        assertThat(doc.getStatus()).isEqualTo("ONLINE");
        verify(presenceRedisRepository, never()).save(any());
    }

    @Test
    void isOnline_sameDebate_shouldReturnTrue() {
        var doc = CachedPresenceDocument.builder()
                .userId(1)
                .status("ONLINE")
                .currentDebate(42)
                .build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.isOnline(1, 42)).isTrue();
    }

    @Test
    void isOnline_otherDebate_shouldReturnFalse() {
        var doc = CachedPresenceDocument.builder()
                .userId(1)
                .status("ONLINE")
                .currentDebate(99)
                .build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.isOnline(1, 42)).isFalse();
    }

    @Test
    void isOnline_userOffline_shouldReturnFalse() {
        var doc = CachedPresenceDocument.builder()
                .userId(1)
                .status("OFFLINE")
                .currentDebate(42)
                .build();
        when(presenceRedisRepository.findById(1)).thenReturn(Optional.of(doc));

        assertThat(service.isOnline(1, 42)).isFalse();
    }

    @Test
    void isOnline_userNotFound_shouldReturnFalse() {
        when(presenceRedisRepository.findById(99)).thenReturn(Optional.empty());

        assertThat(service.isOnline(99, 42)).isFalse();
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
        when(participantService.findCreatorAndModeratorIds(1)).thenReturn(List.of(10, 20, 30));
        var doc10 = CachedPresenceDocument.builder().userId(10).status("ONLINE").currentDebate(1).build();
        var doc20 = CachedPresenceDocument.builder().userId(20).status("OFFLINE").currentDebate(1).build();
        var doc30 = CachedPresenceDocument.builder().userId(30).status("ONLINE").currentDebate(1).build();
        when(presenceRedisRepository.findAllById(List.of(10, 20, 30))).thenReturn(List.of(doc10, doc20, doc30));

        var result = service.getOnlineCreatorOrModeratorIds(1);

        assertThat(result).containsExactly(10, 30);
    }

    @Test
    void getOnlineCreatorOrModeratorIds_noMods_shouldReturnEmpty() {
        when(participantService.findCreatorAndModeratorIds(1)).thenReturn(List.of());

        assertThat(service.getOnlineCreatorOrModeratorIds(1)).isEmpty();
    }

    @Test
    void getOnlineCreatorOrModeratorIds_allOffline_shouldReturnEmpty() {
        when(participantService.findCreatorAndModeratorIds(1)).thenReturn(List.of(10, 20));
        var doc10 = CachedPresenceDocument.builder().userId(10).status("OFFLINE").build();
        var doc20 = CachedPresenceDocument.builder().userId(20).status("OFFLINE").build();
        when(presenceRedisRepository.findAllById(List.of(10, 20))).thenReturn(List.of(doc10, doc20));

        assertThat(service.getOnlineCreatorOrModeratorIds(1)).isEmpty();
    }

    @Test
    void getOnlineCreatorOrModeratorIds_otherDebate_shouldReturnEmpty() {
        when(participantService.findCreatorAndModeratorIds(1)).thenReturn(List.of(10));
        var doc = CachedPresenceDocument.builder()
                .userId(10)
                .status("ONLINE")
                .currentDebate(2)
                .build();
        when(presenceRedisRepository.findAllById(List.of(10))).thenReturn(List.of(doc));

        assertThat(service.getOnlineCreatorOrModeratorIds(1)).isEmpty();
    }

    @Test
    void clearAllPresence_shouldDeleteAll() {
        service.clearAllPresence();

        verify(presenceRedisRepository).deleteAll();
    }
}
