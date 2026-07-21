package com.founder.debateapp.websocket.interceptor;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class DebateSubscriptionAuthorizationInterceptor implements ChannelInterceptor {

    private static final String USER_NOTIFICATION_DESTINATION = "/user/queue/notifications";
    private static final Pattern TOPIC_PATTERN = Pattern.compile("^/topic/debate/([1-9]\\d*)$");

    private final DebateDocumentHelper debateDocumentHelper;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }

        String destination = accessor.getDestination();
        if (destination == null) {
            log.warn("STOMP SUBSCRIBE rejected: missing destination");
            return null;
        }

        var principal = accessor.getUser();
        if (principal == null) {
            log.warn("STOMP SUBSCRIBE rejected: missing principal");
            return null;
        }

        if (USER_NOTIFICATION_DESTINATION.equals(destination)) {
            return message;
        }

        var matcher = TOPIC_PATTERN.matcher(destination);
        if (!matcher.matches()) {
            log.warn("STOMP SUBSCRIBE rejected: destination not allowed={}", destination);
            return null;
        }

        Integer debateId = parsePositiveInteger(matcher.group(1));
        Integer userId = parsePositiveInteger(principal.getName());
        if (debateId == null || userId == null) {
            log.warn("STOMP SUBSCRIBE rejected: invalid debate or user identity");
            return null;
        }

        try {
            debateDocumentHelper.ensureReadAccess(debateId, userId);
            return message;
        } catch (DebateException exception) {
            log.warn("STOMP SUBSCRIBE rejected for userId={}, debateId={}", userId, debateId);
            return null;
        }
    }

    private Integer parsePositiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
