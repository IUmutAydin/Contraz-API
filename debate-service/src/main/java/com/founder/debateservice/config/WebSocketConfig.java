package com.founder.debateservice.config;

import com.founder.debateservice.websocket.interceptor.AuthChannelInterceptor;
import com.founder.debateservice.websocket.interceptor.DebateSubscriptionAuthorizationInterceptor;
import com.founder.debateservice.websocket.interceptor.PresenceChannelInterceptor;
import com.founder.debateservice.websocket.interceptor.WebSocketHandshakeInterceptor;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistryDecorator;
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

    @Value("${websocket.transport.message-size-limit-bytes:65536}")
    private int messageSizeLimitBytes = 64 * 1024;

    @Value("${websocket.transport.send-time-limit-ms:10000}")
    private int sendTimeLimitMs = 10_000;

    @Value("${websocket.transport.send-buffer-size-limit-bytes:524288}")
    private int sendBufferSizeLimitBytes = 512 * 1024;

    @Value("${websocket.transport.time-to-first-message-ms:60000}")
    private int timeToFirstMessageMs = 60_000;

    @Value("${websocket.channel.core-pool-size:4}")
    private int channelCorePoolSize = 4;

    @Value("${websocket.channel.max-pool-size:16}")
    private int channelMaxPoolSize = 16;

    @Value("${websocket.channel.queue-capacity:256}")
    private int channelQueueCapacity = 256;

    @Value("${websocket.heartbeat.pool-size:1}")
    private int heartbeatPoolSize = 1;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.setPreservePublishOrder(false);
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
        configureChannelExecutor(registration);
        registration.interceptors(
                authChannelInterceptor,
                subscriptionAuthorizationInterceptor,
                presenceChannelInterceptor);
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        configureChannelExecutor(registration);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(messageSizeLimitBytes);
        registration.setSendTimeLimit(sendTimeLimitMs);
        registration.setSendBufferSizeLimit(sendBufferSizeLimitBytes);
        registration.setTimeToFirstMessage(timeToFirstMessageMs);
        registration.addDecoratorFactory(handler ->
                new WebSocketSessionRegistryDecorator(handler, webSocketSessionRegistry));
    }

    private void configureChannelExecutor(ChannelRegistration registration) {
        registration.taskExecutor()
                .corePoolSize(channelCorePoolSize)
                .maxPoolSize(channelMaxPoolSize)
                .queueCapacity(channelQueueCapacity);
    }

    @Bean
    TaskScheduler heartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(heartbeatPoolSize);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        return scheduler;
    }
}
