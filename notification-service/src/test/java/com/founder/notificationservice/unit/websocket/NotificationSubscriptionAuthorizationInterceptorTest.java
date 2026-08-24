package com.founder.notificationservice.unit.websocket;

import com.founder.notificationservice.websocket.interceptor.NotificationSubscriptionAuthorizationInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.GenericMessage;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationSubscriptionAuthorizationInterceptorTest {

    private final NotificationSubscriptionAuthorizationInterceptor interceptor =
            new NotificationSubscriptionAuthorizationInterceptor();

    @Test
    void preSend_exactNotificationQueueWithPrincipal_shouldAllow() {
        var message = subscribe("/user/queue/notifications", true);

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    void preSend_missingPrincipal_shouldReject() {
        assertThat(interceptor.preSend(subscribe("/user/queue/notifications", false), null)).isNull();
    }

    @Test
    void preSend_otherDestination_shouldReject() {
        for (var destination : List.of("/queue/notifications", "/user/queue/*", "/topic/notifications", "/app/notifications")) {
            assertThat(interceptor.preSend(subscribe(destination, true), null)).isNull();
        }
    }

    @Test
    void preSend_nonSubscribeMessage_shouldPassThrough() {
        var accessor = StompHeaderAccessor.create(StompCommand.SEND);
        Message<?> message = new GenericMessage<>(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    private Message<?> subscribe(String destination, boolean authenticated) {
        var accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        if (authenticated) {
            accessor.setUser(new UsernamePasswordAuthenticationToken("42", null, List.of()));
        }
        return new GenericMessage<>(new byte[0], accessor.getMessageHeaders());
    }
}
