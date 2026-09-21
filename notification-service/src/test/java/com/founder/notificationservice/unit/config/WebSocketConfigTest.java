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
import org.springframework.messaging.simp.config.TaskExecutorRegistration;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebSocketConfigTest {

    @Test
    void configureMessageBroker_shouldDisablePreservePublishOrderAndUseQueueBroker() {
        var handshakeInterceptor = mock(WebSocketHandshakeInterceptor.class);
        var authChannelInterceptor = mock(AuthChannelInterceptor.class);
        var subscriptionInterceptor = mock(NotificationSubscriptionAuthorizationInterceptor.class);
        var config = new WebSocketConfig(handshakeInterceptor, authChannelInterceptor, subscriptionInterceptor);
        var registry = mock(MessageBrokerRegistry.class);
        var broker = mock(SimpleBrokerRegistration.class);
        when(registry.enableSimpleBroker("/queue")).thenReturn(broker);
        when(broker.setHeartbeatValue(new long[]{30000, 30000})).thenReturn(broker);

        config.configureMessageBroker(registry);

        verify(registry).setPreservePublishOrder(false);
        verify(registry).setUserDestinationPrefix("/user");
    }

    @Test
    void configureClientInboundChannel_shouldRegisterAuthBeforeSubscriptionAuthorization() {
        var handshakeInterceptor = mock(WebSocketHandshakeInterceptor.class);
        var authChannelInterceptor = mock(AuthChannelInterceptor.class);
        var subscriptionInterceptor = mock(NotificationSubscriptionAuthorizationInterceptor.class);
        var config = new WebSocketConfig(handshakeInterceptor, authChannelInterceptor, subscriptionInterceptor);
        var registration = mock(ChannelRegistration.class);
        var taskExecutorRegistration = mock(TaskExecutorRegistration.class);
        when(registration.taskExecutor()).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.corePoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.maxPoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.queueCapacity(anyInt())).thenReturn(taskExecutorRegistration);

        config.configureClientInboundChannel(registration);

        var captor = ArgumentCaptor.forClass(ChannelInterceptor[].class);
        verify(registration).interceptors(captor.capture());
        assertThat(captor.getValue()).containsExactly(authChannelInterceptor, subscriptionInterceptor);
    }

    @Test
    void configureClientOutboundChannel_shouldUseBoundedExecutor() {
        var config = new WebSocketConfig(
                mock(WebSocketHandshakeInterceptor.class),
                mock(AuthChannelInterceptor.class),
                mock(NotificationSubscriptionAuthorizationInterceptor.class));
        var registration = mock(ChannelRegistration.class);
        var taskExecutorRegistration = mock(TaskExecutorRegistration.class);
        when(registration.taskExecutor()).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.corePoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.maxPoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.queueCapacity(anyInt())).thenReturn(taskExecutorRegistration);

        config.configureClientOutboundChannel(registration);

        verify(taskExecutorRegistration).corePoolSize(4);
        verify(taskExecutorRegistration).maxPoolSize(16);
        verify(taskExecutorRegistration).queueCapacity(256);
    }

    @Test
    void configureWebSocketTransport_shouldSetTransportLimits() {
        var config = new WebSocketConfig(
                mock(WebSocketHandshakeInterceptor.class),
                mock(AuthChannelInterceptor.class),
                mock(NotificationSubscriptionAuthorizationInterceptor.class));
        var registration = mock(WebSocketTransportRegistration.class);

        config.configureWebSocketTransport(registration);

        verify(registration).setMessageSizeLimit(64 * 1024);
        verify(registration).setSendTimeLimit(10_000);
        verify(registration).setSendBufferSizeLimit(512 * 1024);
        verify(registration).setTimeToFirstMessage(60_000);
    }
}
