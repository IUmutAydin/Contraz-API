package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.ParticipantContextResponse;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.service.redis.PresenceTimerService;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.websocket.handler.WebSocketDisconnectHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyInt;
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
    private ParticipantService participantService;

    @Mock
    private PresenceTimerService presenceTimerService;

    @Mock
    private DebateServiceHelper debateServiceHelper;

    @InjectMocks
    private WebSocketDisconnectHandler handler;

    private SessionDisconnectEvent createDisconnectEvent(Integer userId) {
        SessionDisconnectEvent event = org.mockito.Mockito.mock(SessionDisconnectEvent.class);
        when(event.getSessionId()).thenReturn("session-" + userId);
        if (userId != null) {
            var principal = new UsernamePasswordAuthenticationToken(userId.toString(), null, List.of());
            when(event.getUser()).thenReturn(principal);
        } else {
            when(event.getUser()).thenReturn(null);
        }
        return event;
    }

    private void givenOfflinePresence(SessionDisconnectEvent event, Integer userId, Integer debateId) {
        when(presenceService.setOffline(userId, event.getSessionId()))
                .thenReturn(Optional.of(CachedPresenceDocument.builder()
                        .userId(userId)
                        .currentDebate(debateId)
                        .build()));
        if (debateId != null) {
            when(debateServiceHelper.isLive(debateId)).thenReturn(true);
        }
    }

    @Test
    void handleDisconnect_moderatorDisconnects_noOtherMods_shouldStartBothTimers() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        var participant = LiveParticipantDocument.builder()
                .role("MODERATOR")
                .status("ACCEPTED")
                .build();
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of());

        handler.handleDisconnect(event);

        verify(presenceTimerService).startParticipantGrace(10, 42);
        verify(presenceTimerService).startDebateDepletion(10);
    }

    @Test
    void handleDisconnect_creatorDisconnects_noOtherMods_shouldStartBothTimers() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        var participant = LiveParticipantDocument.builder()
                .role("CREATOR")
                .status("ACCEPTED")
                .build();
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of());

        handler.handleDisconnect(event);

        verify(presenceTimerService).startParticipantGrace(10, 42);
        verify(presenceTimerService).startDebateDepletion(10);
    }

    @Test
    void handleDisconnect_regularParticipant_shouldStartParticipantGraceOnly() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        var participant = LiveParticipantDocument.builder()
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .build();
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);

        handler.handleDisconnect(event);

        verify(presenceTimerService).startParticipantGrace(10, 42);
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
        verify(presenceService, never()).getOnlineCreatorOrModeratorIds(anyInt());
    }

    @Test
    void handleDisconnect_otherModsOnline_shouldStartParticipantGraceButSkipDepletion() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        var participant = LiveParticipantDocument.builder()
                .role("MODERATOR")
                .status("ACCEPTED")
                .build();
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of(99));

        handler.handleDisconnect(event);

        verify(presenceTimerService).startParticipantGrace(10, 42);
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }

    @Test
    void handleDisconnect_noCurrentDebate_shouldNotStartTimer() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, null);

        handler.handleDisconnect(event);

        verify(presenceTimerService, never()).startParticipantGrace(anyInt(), anyInt());
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }

    @Test
    void handleDisconnect_nullUser_shouldReturnEarly() {
        var event = createDisconnectEvent(null);

        handler.handleDisconnect(event);

        verify(presenceService, never()).setOffline(anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void handleDisconnect_invalidUserId_shouldReturnEarly() {
        SessionDisconnectEvent event = org.mockito.Mockito.mock(SessionDisconnectEvent.class);
        var principal = new UsernamePasswordAuthenticationToken("abc", null, List.of());
        when(event.getUser()).thenReturn(principal);

        handler.handleDisconnect(event);

        verify(presenceService, never()).setOffline(anyInt(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void handleDisconnect_staleSession_shouldNotStartTimer() {
        var event = createDisconnectEvent(42);
        when(presenceService.setOffline(42, event.getSessionId())).thenReturn(Optional.empty());

        handler.handleDisconnect(event);

        verify(presenceTimerService, never()).startParticipantGrace(anyInt(), anyInt());
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }

    @Test
    void handleDisconnect_participantNotFound_shouldNotStartTimer() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(null);
        when(participantService.findCurrentParticipant(10, 42)).thenReturn(Optional.empty());

        handler.handleDisconnect(event);

        verify(presenceTimerService, never()).startParticipantGrace(anyInt(), anyInt());
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }

    @Test
    void handleDisconnect_cacheMiss_shouldUseDatabaseParticipant() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(null);
        when(participantService.findCurrentParticipant(10, 42))
                .thenReturn(Optional.of(ParticipantContextResponse.builder()
                        .role(ParticipantRole.MODERATOR)
                        .status(ParticipantStatus.ACCEPTED)
                        .build()));
        when(presenceService.getOnlineCreatorOrModeratorIds(10)).thenReturn(List.of());

        handler.handleDisconnect(event);

        verify(presenceTimerService).startParticipantGrace(10, 42);
        verify(presenceTimerService).startDebateDepletion(10);
    }

    @Test
    void handleDisconnect_nonAcceptedParticipant_shouldNotStartTimer() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        var participant = LiveParticipantDocument.builder()
                .role("PARTICIPANT")
                .status("KICKED")
                .build();
        when(participantCacheService.findCachedParticipant(10, 42)).thenReturn(participant);

        handler.handleDisconnect(event);

        verify(presenceTimerService, never()).startParticipantGrace(anyInt(), anyInt());
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }

    @Test
    void handleDisconnect_terminalDebate_shouldSkipGraceAndDepletion() {
        var event = createDisconnectEvent(42);
        givenOfflinePresence(event, 42, 10);
        when(debateServiceHelper.isLive(10)).thenReturn(false);

        handler.handleDisconnect(event);

        verify(presenceTimerService, never()).startParticipantGrace(anyInt(), anyInt());
        verify(presenceTimerService, never()).startDebateDepletion(anyInt());
    }
}
