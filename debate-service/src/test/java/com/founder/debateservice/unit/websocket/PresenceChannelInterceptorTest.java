package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.websocket.interceptor.PresenceChannelInterceptor;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.GenericMessage;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PresenceChannelInterceptorTest {

    @Mock
    private PresenceService presenceService;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private PresenceChannelInterceptor interceptor;

    private Message<?> createSubscribeMessage(String destination, String principalName) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setSessionId("session-10");
        accessor.setDestination(destination);
        if (principalName != null) {
            accessor.setUser(new UsernamePasswordAuthenticationToken(principalName, null, List.of()));
        }
        return new GenericMessage<>(new byte[0], accessor.getMessageHeaders());
    }

    private Message<?> createMessageWithCommand(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        return new GenericMessage<>(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void preSend_subscribeToDebateTopic_shouldSetOnline() {
        var message = createSubscribeMessage("/topic/debate/42", "10");

        interceptor.preSend(message, null);

        verify(webSocketSessionRegistry).bindDebate(10, "session-10", 42);
        verify(presenceService).setOnline(10, 42, "session-10");
    }

    @Test
    void preSend_subscribeToNonDebateTopic_shouldNotSetOnline() {
        var message = createSubscribeMessage("/topic/other", "10");

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_subscribeNoPrincipal_shouldSkip() {
        var message = createSubscribeMessage("/topic/debate/42", null);

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_nonSubscribeCommand_shouldSkip() {
        var message = createMessageWithCommand(StompCommand.SEND);

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_subscribeInvalidDebateId_shouldSkip() {
        var message = createSubscribeMessage("/topic/debate/abc", "10");

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_subscribeNullDestination_shouldSkip() {
        var message = createSubscribeMessage(null, "10");

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_connectCommand_shouldSkip() {
        var message = createMessageWithCommand(StompCommand.CONNECT);

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOnline(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_unsubscribeWithPrincipal_shouldNotChangePresence() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        accessor.setUser(new UsernamePasswordAuthenticationToken("10", null, List.of()));
        var message = new GenericMessage<>(new byte[0], accessor.getMessageHeaders());

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOffline(anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void preSend_unsubscribeNoPrincipal_shouldSkip() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        var message = new GenericMessage<>(new byte[0], accessor.getMessageHeaders());

        interceptor.preSend(message, null);

        verify(presenceService, never()).setOffline(anyInt(), org.mockito.ArgumentMatchers.anyString());
    }
}
