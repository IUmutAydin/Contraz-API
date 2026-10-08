package com.founder.debateservice.unit.config;

import com.founder.debateservice.config.WebSocketConfig;
import com.founder.debateservice.websocket.interceptor.AuthChannelInterceptor;
import com.founder.debateservice.websocket.interceptor.DebateSubscriptionAuthorizationInterceptor;
import com.founder.debateservice.websocket.interceptor.PresenceChannelInterceptor;
import com.founder.debateservice.websocket.interceptor.WebSocketHandshakeInterceptor;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.SimpleBrokerRegistration;
import org.springframework.messaging.simp.config.TaskExecutorRegistration;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketConfigTest {

    @Mock
    private WebSocketHandshakeInterceptor handshakeInterceptor;

    @Mock
    private AuthChannelInterceptor authChannelInterceptor;

    @Mock
    private DebateSubscriptionAuthorizationInterceptor subscriptionAuthorizationInterceptor;

    @Mock
    private PresenceChannelInterceptor presenceChannelInterceptor;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @Mock
    private ChannelRegistration registration;

    @Mock
    private MessageBrokerRegistry messageBrokerRegistry;

    @Mock
    private SimpleBrokerRegistration simpleBrokerRegistration;

    @Mock
    private WebSocketTransportRegistration webSocketTransportRegistration;

    @Mock
    private TaskExecutorRegistration taskExecutorRegistration;

    @Test
    void configureMessageBroker_shouldDisablePreservePublishOrder() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor,
                webSocketSessionRegistry);
        when(messageBrokerRegistry.enableSimpleBroker("/topic"))
                .thenReturn(simpleBrokerRegistration);
        when(simpleBrokerRegistration.setHeartbeatValue(new long[]{30000, 30000}))
                .thenReturn(simpleBrokerRegistration);

        config.configureMessageBroker(messageBrokerRegistry);

        verify(messageBrokerRegistry).setPreservePublishOrder(false);
    }

    @Test
    void configureClientInboundChannel_subscriptionAuthorizationShouldPrecedePresence() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor,
                webSocketSessionRegistry);
        stubChannelExecutor();

        config.configureClientInboundChannel(registration);

        ArgumentCaptor<ChannelInterceptor[]> captor = ArgumentCaptor.forClass(ChannelInterceptor[].class);
        verify(registration).interceptors(captor.capture());
        assertThat(captor.getValue()).containsExactly(
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);
    }

    @Test
    void configureClientOutboundChannel_shouldUseBoundedExecutor() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor,
                webSocketSessionRegistry);
        stubChannelExecutor();

        config.configureClientOutboundChannel(registration);

        verify(taskExecutorRegistration).corePoolSize(4);
        verify(taskExecutorRegistration).maxPoolSize(16);
        verify(taskExecutorRegistration).queueCapacity(256);
    }

    @Test
    void configureWebSocketTransport_shouldRegisterSessionDecorator() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor,
                webSocketSessionRegistry);

        config.configureWebSocketTransport(webSocketTransportRegistration);

        verify(webSocketTransportRegistration).setMessageSizeLimit(64 * 1024);
        verify(webSocketTransportRegistration).setSendTimeLimit(10_000);
        verify(webSocketTransportRegistration).setSendBufferSizeLimit(512 * 1024);
        verify(webSocketTransportRegistration).setTimeToFirstMessage(60_000);
        verify(webSocketTransportRegistration).addDecoratorFactory(any());
    }

    private void stubChannelExecutor() {
        when(registration.taskExecutor()).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.corePoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.maxPoolSize(anyInt())).thenReturn(taskExecutorRegistration);
        when(taskExecutorRegistration.queueCapacity(anyInt())).thenReturn(taskExecutorRegistration);
    }
}
