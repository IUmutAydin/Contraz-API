package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketSessionRegistryTest {

    @Mock
    private WebSocketSession session;

    @Test
    void close_registeredSession_shouldCloseCurrentUserSession() throws Exception {
        var registry = new WebSocketSessionRegistry();
        when(session.getAttributes()).thenReturn(Map.of("userId", 42));
        when(session.getId()).thenReturn("session-42");
        when(session.isOpen()).thenReturn(true);

        registry.register(session);
        registry.bindDebate(42, "session-42", 10);
        registry.close(42, 10, CloseStatus.POLICY_VIOLATION);

        verify(session).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void close_unknownUser_shouldDoNothing() throws Exception {
        var registry = new WebSocketSessionRegistry();

        registry.close(42, 10, CloseStatus.NORMAL);

        verify(session, never()).close(CloseStatus.NORMAL);
    }

    @Test
    void close_differentDebate_shouldKeepCurrentSessionOpen() throws Exception {
        var registry = new WebSocketSessionRegistry();
        when(session.getAttributes()).thenReturn(Map.of("userId", 42));
        when(session.getId()).thenReturn("session-42");

        registry.register(session);
        registry.bindDebate(42, "session-42", 20);
        registry.close(42, 10, CloseStatus.NORMAL);

        verify(session, never()).close(CloseStatus.NORMAL);
    }

    @Test
    void hasDebate_boundSession_shouldReturnTrue() {
        var registry = new WebSocketSessionRegistry();
        when(session.getAttributes()).thenReturn(Map.of("userId", 42));
        when(session.getId()).thenReturn("session-42");

        registry.register(session);
        registry.bindDebate(42, "session-42", 10);

        assertThat(registry.hasDebate(10)).isTrue();
    }

    @Test
    void hasDebate_withoutBoundSession_shouldReturnFalse() {
        var registry = new WebSocketSessionRegistry();

        assertThat(registry.hasDebate(10)).isFalse();
    }

    @Test
    void unregister_oldSession_shouldNotRemoveReplacementSession() throws Exception {
        var registry = new WebSocketSessionRegistry();
        var replacement = org.mockito.Mockito.mock(WebSocketSession.class);
        when(session.getAttributes()).thenReturn(Map.of("userId", 42));
        when(session.isOpen()).thenReturn(true);
        when(replacement.getAttributes()).thenReturn(Map.of("userId", 42));
        when(replacement.getId()).thenReturn("replacement");
        when(replacement.isOpen()).thenReturn(true);

        registry.register(session);
        registry.register(replacement);
        registry.bindDebate(42, "replacement", 10);
        registry.unregister(session);
        registry.close(42, 10, CloseStatus.NORMAL);

        verify(replacement).close(CloseStatus.NORMAL);
    }

    @Test
    void register_replacementSession_shouldClosePreviousSession() throws Exception {
        var registry = new WebSocketSessionRegistry();
        var replacement = org.mockito.Mockito.mock(WebSocketSession.class);
        when(session.getAttributes()).thenReturn(Map.of("userId", 42));
        when(session.getId()).thenReturn("session-42");
        when(session.isOpen()).thenReturn(true);
        when(replacement.getAttributes()).thenReturn(Map.of("userId", 42));
        when(replacement.getId()).thenReturn("replacement");

        registry.register(session);
        registry.register(replacement);

        verify(session).close(CloseStatus.SESSION_NOT_RELIABLE);
    }
}
