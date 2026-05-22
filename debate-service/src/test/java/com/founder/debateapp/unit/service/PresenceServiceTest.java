package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.redis.CachedPresenceDocument;
import com.founder.debateapp.repository.redis.PresenceRedisRepository;
import com.founder.debateapp.service.redis.PresenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceServiceTest {

    @Mock
    private PresenceRedisRepository presenceRedisRepository;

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
}
