package com.founder.debateapp.unit.websocket;

import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.PresenceService;
import com.founder.debateapp.websocket.handler.WebSocketDisconnectHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketDisconnectHandlerTest {

    @Mock
    private PresenceService presenceService;

    @Mock
    private DebateParticipantCacheService participantCacheService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOps;

    @InjectMocks
    private WebSocketDisconnectHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    private SessionDisconnectEvent createDisconnectEvent(Integer userId) {
        SessionDisconnectEvent event = mock(SessionDisconnectEvent.class);
        if (userId != null) {
            var principal = new UsernamePasswordAuthenticationToken(userId.toString(), null, List.of());
            when(event.getUser()).thenReturn(principal);
        } else {
            when(event.getUser()).thenReturn(null);
        }
        return event;
    }

    @Test
    void handleDisconnect_moderatorDisconnects_noOtherMods_shouldSetDepleteKey() {
        var event = createDisconnectEvent(42);
        var participant = LiveParticipantDocument.builder()
                .role("MODERATOR").build();
        when(presenceService.getCurrentDebate(42)).thenReturn(10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of());

        handler.handleDisconnect(event);

        verify(presenceService).setOffline(42);
        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:10"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
    }

    @Test
    void handleDisconnect_creatorDisconnects_noOtherMods_shouldSetDepleteKey() {
        var event = createDisconnectEvent(42);
        var participant = LiveParticipantDocument.builder()
                .role("CREATOR").build();
        when(presenceService.getCurrentDebate(42)).thenReturn(10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of());

        handler.handleDisconnect(event);

        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:10"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
    }

    @Test
    void handleDisconnect_regularParticipant_shouldNotSetDepleteKey() {
        var event = createDisconnectEvent(42);
        var participant = LiveParticipantDocument.builder()
                .role("PARTICIPANT").build();
        when(presenceService.getCurrentDebate(42)).thenReturn(10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);

        handler.handleDisconnect(event);

        verify(presenceService).setOffline(42);
        verify(valueOps, never()).set(ArgumentMatchers.anyString(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void handleDisconnect_otherModsOnline_shouldSkip() {
        var event = createDisconnectEvent(42);
        var participant = LiveParticipantDocument.builder()
                .role("CREATOR").build();
        when(presenceService.getCurrentDebate(42)).thenReturn(10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of(99));

        handler.handleDisconnect(event);

        verify(presenceService).setOffline(42);
        verify(valueOps, never()).set(ArgumentMatchers.anyString(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void handleDisconnect_noCurrentDebate_shouldNotSetDepleteKey() {
        var event = createDisconnectEvent(42);
        when(presenceService.getCurrentDebate(42)).thenReturn(null);

        handler.handleDisconnect(event);

        verify(presenceService).setOffline(42);
        verify(valueOps, never()).set(ArgumentMatchers.anyString(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void handleDisconnect_nullUser_shouldReturnEarly() {
        var event = createDisconnectEvent(null);

        handler.handleDisconnect(event);

        verify(presenceService, never()).setOffline(ArgumentMatchers.anyInt());
    }

    @Test
    void handleDisconnect_invalidUserId_shouldReturnEarly() {
        SessionDisconnectEvent event = mock(SessionDisconnectEvent.class);
        var principal = new UsernamePasswordAuthenticationToken("abc", null, List.of());
        when(event.getUser()).thenReturn(principal);

        handler.handleDisconnect(event);

        verify(presenceService, never()).setOffline(ArgumentMatchers.anyInt());
    }

    @Test
    void handleDisconnect_participantNotFound_shouldNotSetDepleteKey() {
        var event = createDisconnectEvent(42);
        when(presenceService.getCurrentDebate(42)).thenReturn(10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(null);

        handler.handleDisconnect(event);

        verify(presenceService).setOffline(42);
        verify(valueOps, never()).set(ArgumentMatchers.anyString(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void handleDisconnect_shouldAlwaysCallSetOffline() {
        var event = createDisconnectEvent(42);
        when(presenceService.getCurrentDebate(42)).thenReturn(null);

        assertThatCode(() -> handler.handleDisconnect(event)).doesNotThrowAnyException();

        verify(presenceService).setOffline(42);
    }
}
