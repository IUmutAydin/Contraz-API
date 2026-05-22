package com.founder.debateapp.websocket.interceptor;

import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionGuardInterceptor implements ChannelInterceptor {

    private final DebateParticipantCacheService participantCacheService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = StompHeaderAccessor.wrap(message);

        if (!StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }

        String destination = accessor.getDestination();
        if (destination == null || !destination.startsWith("/topic/debate/")) {
            return message;
        }

        var principal = accessor.getUser();
        if (!(principal instanceof Authentication auth)) {
            log.warn("SUBSCRIBE rejected: no authentication for destination={}", destination);
            throw new IllegalArgumentException("Not authenticated");
        }

        var userPrincipal = (UserPrincipal) auth.getPrincipal();
        Integer userId = userPrincipal.id();

        Integer debateId = extractDebateId(destination);
        if (debateId == null) {
            return message;
        }

        var cached = participantCacheService.findCachedParticipant(debateId, userId);
        if (cached == null || !"ACCEPTED".equals(cached.getStatus())) {
            log.warn("SUBSCRIBE rejected: userId={} not accepted in debateId={}", userId, debateId);
            throw new IllegalArgumentException("Not an accepted participant");
        }

        log.debug("SUBSCRIBE allowed: userId={} to destination={}", userId, destination);
        return message;
    }

    private Integer extractDebateId(String destination) {
        var parts = destination.split("/");
        if (parts.length < 4) return null;
        try {
            return Integer.parseInt(parts[3]);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
