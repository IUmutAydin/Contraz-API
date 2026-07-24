package com.founder.debateapp.unit.config;

import com.founder.debateapp.config.WebSocketConfig;
import com.founder.debateapp.websocket.interceptor.AuthChannelInterceptor;
import com.founder.debateapp.websocket.interceptor.DebateSubscriptionAuthorizationInterceptor;
import com.founder.debateapp.websocket.interceptor.PresenceChannelInterceptor;
import com.founder.debateapp.websocket.interceptor.WebSocketHandshakeInterceptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.SimpleBrokerRegistration;
import org.springframework.messaging.support.ChannelInterceptor;

import static org.assertj.core.api.Assertions.assertThat;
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
    private ChannelRegistration registration;

    @Mock
    private MessageBrokerRegistry messageBrokerRegistry;

    @Mock
    private SimpleBrokerRegistration simpleBrokerRegistration;

    @Test
    void configureMessageBroker_shouldPreservePublishOrder() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);
        when(messageBrokerRegistry.enableSimpleBroker("/topic", "/queue"))
                .thenReturn(simpleBrokerRegistration);
        when(simpleBrokerRegistration.setHeartbeatValue(new long[]{30000, 30000}))
                .thenReturn(simpleBrokerRegistration);

        config.configureMessageBroker(messageBrokerRegistry);

        verify(messageBrokerRegistry).setPreservePublishOrder(true);
    }

    @Test
    void configureClientInboundChannel_subscriptionAuthorizationShouldPrecedePresence() {
        WebSocketConfig config = new WebSocketConfig(
                handshakeInterceptor,
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);

        config.configureClientInboundChannel(registration);

        ArgumentCaptor<ChannelInterceptor[]> captor = ArgumentCaptor.forClass(ChannelInterceptor[].class);
        verify(registration).interceptors(captor.capture());
        assertThat(captor.getValue()).containsExactly(
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);
    }
}
