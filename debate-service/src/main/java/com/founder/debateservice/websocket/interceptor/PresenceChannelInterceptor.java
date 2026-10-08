package com.founder.debateservice.websocket.interceptor;

import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PresenceChannelInterceptor implements ChannelInterceptor {

    private static final String TOPIC_PREFIX = "/topic/debate/";

    private final PresenceService presenceService;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = StompHeaderAccessor.wrap(message);
        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith(TOPIC_PREFIX)) {
                var principal = accessor.getUser();
                if (principal != null) {
                    Integer userId = Integer.valueOf(principal.getName());
                    Integer debateId = parseDebateId(destination);
                    if (debateId != null) {
                        webSocketSessionRegistry.bindDebate(
                                userId, accessor.getSessionId(), debateId);
                        presenceService.setOnline(userId, debateId, accessor.getSessionId());
                        log.debug("Presence ONLINE via SUBSCRIBE: userId={}, debateId={}, sessionId={}",
                                userId, debateId, accessor.getSessionId());
                    }
                }
            }
        }
        return message;
    }

    private Integer parseDebateId(String destination) {
        try {
            return Integer.valueOf(destination.substring(TOPIC_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
