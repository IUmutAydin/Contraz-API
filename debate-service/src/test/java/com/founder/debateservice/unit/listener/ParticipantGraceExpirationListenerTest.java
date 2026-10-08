package com.founder.debateservice.unit.listener;

import com.founder.debateservice.listener.ParticipantGraceExpirationListener;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.redis.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParticipantGraceExpirationListenerTest {

    @Mock
    private RedisMessageListenerContainer container;

    @Mock
    private ParticipantService participantService;

    @Mock
    private PresenceService presenceService;

    private ParticipantGraceExpirationListener listener;

    @BeforeEach
    void setUp() {
        listener = new ParticipantGraceExpirationListener(container, participantService, presenceService);
    }

    @Test
    void onMessage_participantGraceExpired_offlineUser_shouldLeaveThroughParticipantService() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:participant:grace:42:17");
        when(presenceService.isOnline(17, 42)).thenReturn(false);

        listener.onMessage(message, null);

        verify(participantService).leave(42, 17);
    }

    @Test
    void onMessage_participantGraceExpired_reconnectedUser_shouldSkipLeave() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:participant:grace:42:17");
        when(presenceService.isOnline(17, 42)).thenReturn(true);

        listener.onMessage(message, null);

        verify(participantService, never()).leave(anyInt(), anyInt());
    }

    @Test
    void onMessage_otherKey_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:deplete:42");

        listener.onMessage(message, null);

        verifyNoLeave();
    }

    @Test
    void onMessage_invalidIds_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:participant:grace:abc:17");

        listener.onMessage(message, null);

        verifyNoLeave();
    }

    private void verifyNoLeave() {
        verify(participantService, never()).leave(anyInt(), anyInt());
    }
}
