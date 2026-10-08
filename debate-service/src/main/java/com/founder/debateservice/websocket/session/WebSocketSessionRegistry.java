package com.founder.debateservice.websocket.session;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
public class WebSocketSessionRegistry {

    private static final String USER_ID_ATTRIBUTE = "userId";

    private final Map<Integer, RegisteredSession> sessions = new ConcurrentHashMap<>();

    public void register(WebSocketSession session) {
        var userId = resolveUserId(session);
        if (userId == null) {
            log.debug("WebSocket session registration skipped: missing userId, sessionId={}", session.getId());
            return;
        }
        var previous = sessions.put(userId, new RegisteredSession(session, null));
        if (previous != null && previous.session() != session) {
            closeSession(userId, previous.session(), CloseStatus.SESSION_NOT_RELIABLE);
        }
        log.debug("WebSocket session registered for userId={}, sessionId={}", userId, session.getId());
    }

    public void bindDebate(Integer userId, String sessionId, Integer debateId) {
        if (userId == null || sessionId == null || debateId == null) return;
        sessions.computeIfPresent(userId, (ignored, registered) -> {
            if (!registered.session().getId().equals(sessionId)) return registered;
            return new RegisteredSession(registered.session(), debateId);
        });
    }

    public void unregister(WebSocketSession session) {
        var userId = resolveUserId(session);
        if (userId == null) return;

        var removed = new AtomicBoolean();
        sessions.computeIfPresent(userId, (ignored, registered) -> {
            if (registered.session() != session) return registered;
            removed.set(true);
            return null;
        });
        if (removed.get()) {
            log.debug("WebSocket session unregistered for userId={}, sessionId={}", userId, session.getId());
        }
    }

    public void close(Integer userId, Integer debateId, CloseStatus closeStatus) {
        var registered = sessions.get(userId);
        if (registered == null || registered.debateId() == null
                || !registered.debateId().equals(debateId)
                || !sessions.remove(userId, registered)) return;
        closeSession(userId, registered.session(), closeStatus);
    }

    public boolean hasDebate(Integer debateId) {
        if (debateId == null) return false;
        for (var registered : sessions.values()) {
            if (debateId.equals(registered.debateId())) return true;
        }
        return false;
    }

    private void closeSession(Integer userId, WebSocketSession session, CloseStatus closeStatus) {
        if (!session.isOpen()) return;

        try {
            session.close(closeStatus);
            log.debug("WebSocket session closed for userId={}, sessionId={}, status={}",
                    userId, session.getId(), closeStatus);
        } catch (IOException exception) {
            log.warn("WebSocket session close failed for userId={}, sessionId={}", userId, session.getId(), exception);
        }
    }

    private Integer resolveUserId(WebSocketSession session) {
        var value = session.getAttributes().get(USER_ID_ATTRIBUTE);
        if (value instanceof Integer userId) return userId;
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String string) {
            try {
                return Integer.valueOf(string);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private record RegisteredSession(WebSocketSession session, Integer debateId) {
    }
}
