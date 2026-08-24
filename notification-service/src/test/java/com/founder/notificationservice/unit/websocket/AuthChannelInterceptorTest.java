package com.founder.notificationservice.unit.websocket;

import com.founder.notificationservice.security.UserPrincipal;
import com.founder.notificationservice.websocket.interceptor.AuthChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.GenericMessage;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthChannelInterceptorTest {

    private AuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new AuthChannelInterceptor();
    }

    @Test
    void preSend_connectWithSessionIdentity_shouldSetAuthenticatedPrincipal() {
        var attributes = new HashMap<String, Object>();
        attributes.put("userId", 42);
        attributes.put("email", "user@example.com");
        attributes.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        var result = interceptor.preSend(connectMessage(attributes), null);

        assertThat(result).isNotNull();
        var accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertThat(accessor).isNotNull();
        Authentication authentication = (Authentication) accessor.getUser();
        assertThat(authentication.getPrincipal()).isInstanceOf(UserPrincipal.class);
        assertThat(authentication.getName()).isEqualTo("42");
        assertThat(authentication.getAuthorities()).extracting("authority")
                .containsExactly("ROLE_USER");
    }

    @Test
    void preSend_connectWithoutSessionAttributes_shouldReject() {
        assertThat(interceptor.preSend(connectMessage(null), null)).isNull();
    }

    @Test
    void preSend_nonConnectMessage_shouldPassThrough() {
        var accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        Message<?> message = new GenericMessage<>(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    private Message<?> connectMessage(Map<String, Object> attributes) {
        var accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (attributes != null) accessor.setSessionAttributes(attributes);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
