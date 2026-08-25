package com.founder.debateapp.config;

import com.founder.debateapp.websocket.interceptor.AuthChannelInterceptor;
import com.founder.debateapp.websocket.interceptor.DebateSubscriptionAuthorizationInterceptor;
import com.founder.debateapp.websocket.interceptor.PresenceChannelInterceptor;
import com.founder.debateapp.websocket.interceptor.WebSocketHandshakeInterceptor;
import com.founder.debateapp.websocket.session.WebSocketSessionRegistry;
import com.founder.debateapp.websocket.session.WebSocketSessionRegistryDecorator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import java.util.Arrays;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketHandshakeInterceptor handshakeInterceptor;
    private final AuthChannelInterceptor authChannelInterceptor;
    private final DebateSubscriptionAuthorizationInterceptor subscriptionAuthorizationInterceptor;
    private final PresenceChannelInterceptor presenceChannelInterceptor;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost:*}")
    private String allowedOrigins;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.setPreservePublishOrder(true);
        config.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{30000, 30000})
                .setTaskScheduler(heartbeatScheduler());
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/debate")
                .setAllowedOriginPatterns(allowedOrigins.split(","))
                .addInterceptors(handshakeInterceptor)
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(handler ->
                new WebSocketSessionRegistryDecorator(handler, webSocketSessionRegistry));
    }

    @Bean
    TaskScheduler heartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        return scheduler;
    }
}
