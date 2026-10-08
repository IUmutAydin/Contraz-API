package com.founder.debateservice.unit.listener;

import com.founder.debateservice.listener.DebateDepletionListener;
import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.redis.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateDepletionListenerTest {

    @Mock
    private RedisMessageListenerContainer container;

    @Mock
    private DebateService debateService;

    @Mock
    private PresenceService presenceService;

    private DebateDepletionListener listener;

    @BeforeEach
    void setUp() {
        listener = new DebateDepletionListener(container, debateService, presenceService);
    }

    @Test
    void onMessage_depleteKeyExpired_noOnlineMods_shouldDeplete() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:deplete:42");
        when(presenceService.getOnlineCreatorOrModeratorIds(42)).thenReturn(List.of());

        listener.onMessage(message, null);

        verify(debateService).deplete(42);
    }

    @Test
    void onMessage_depleteKeyExpired_onlineMods_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:deplete:42");
        when(presenceService.getOnlineCreatorOrModeratorIds(42)).thenReturn(List.of(99));

        listener.onMessage(message, null);

        verify(debateService, never()).deplete(org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void onMessage_nonDepleteKey_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("other:key");

        listener.onMessage(message, null);

        verify(debateService, never()).deplete(org.mockito.ArgumentMatchers.anyInt());
        verify(presenceService, never()).getOnlineCreatorOrModeratorIds(org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void onMessage_invalidDebateId_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn("debate:deplete:abc");

        listener.onMessage(message, null);

        verify(debateService, never()).deplete(org.mockito.ArgumentMatchers.anyInt());
        verify(presenceService, never()).getOnlineCreatorOrModeratorIds(org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void onMessage_nullKey_shouldSkip() {
        Message message = mock(Message.class);
        when(message.toString()).thenReturn(null);

        listener.onMessage(message, null);

        verify(debateService, never()).deplete(org.mockito.ArgumentMatchers.anyInt());
    }
}
