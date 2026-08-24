package com.founder.notificationservice.unit.config;

import com.founder.notificationservice.config.WebSocketConfig;
import com.founder.notificationservice.websocket.interceptor.AuthChannelInterceptor;
import com.founder.notificationservice.websocket.interceptor.NotificationSubscriptionAuthorizationInterceptor;
import com.founder.notificationservice.websocket.interceptor.WebSocketHandshakeInterceptor;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.SimpleBrokerRegistration;
import org.springframework.messaging.support.ChannelInterceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebSocketConfigTest {

    @Test
    void configureMessageBroker_shouldPreservePublishOrderAndUseQueueBroker() {
        var handshakeInterceptor = mock(WebSocketHandshakeInterceptor.class);
        var authChannelInterceptor = mock(AuthChannelInterceptor.class);
        var subscriptionInterceptor = mock(NotificationSubscriptionAuthorizationInterceptor.class);
        var config = new WebSocketConfig(handshakeInterceptor, authChannelInterceptor, subscriptionInterceptor);
        var registry = mock(MessageBrokerRegistry.class);
        var broker = mock(SimpleBrokerRegistration.class);
        when(registry.enableSimpleBroker("/queue")).thenReturn(broker);
        when(broker.setHeartbeatValue(new long[]{30000, 30000})).thenReturn(broker);

        config.configureMessageBroker(registry);

        verify(registry).setPreservePublishOrder(true);
        verify(registry).setUserDestinationPrefix("/user");
    }

    @Test
    void configureClientInboundChannel_shouldRegisterAuthBeforeSubscriptionAuthorization() {
        var handshakeInterceptor = mock(WebSocketHandshakeInterceptor.class);
        var authChannelInterceptor = mock(AuthChannelInterceptor.class);
        var subscriptionInterceptor = mock(NotificationSubscriptionAuthorizationInterceptor.class);
        var config = new WebSocketConfig(handshakeInterceptor, authChannelInterceptor, subscriptionInterceptor);
        var registration = mock(ChannelRegistration.class);

        config.configureClientInboundChannel(registration);

        var captor = ArgumentCaptor.forClass(ChannelInterceptor[].class);
        verify(registration).interceptors(captor.capture());
        assertThat(captor.getValue()).containsExactly(authChannelInterceptor, subscriptionInterceptor);
    }
}
