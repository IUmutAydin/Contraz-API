package com.founder.notificationservice.websocket.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NotificationSubscriptionAuthorizationInterceptor implements ChannelInterceptor {

    private static final String NOTIFICATION_DESTINATION = "/user/queue/notifications";

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }

        if (accessor.getUser() == null) {
            log.warn("STOMP SUBSCRIBE rejected: missing principal");
            return null;
        }

        if (!NOTIFICATION_DESTINATION.equals(accessor.getDestination())) {
            log.warn("STOMP SUBSCRIBE rejected: destination not allowed={}", accessor.getDestination());
            return null;
        }

        return message;
    }
}
