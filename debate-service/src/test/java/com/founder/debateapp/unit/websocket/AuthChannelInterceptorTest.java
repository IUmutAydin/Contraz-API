package com.founder.debateapp.unit.websocket;

import com.founder.debateapp.websocket.interceptor.AuthChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class AuthChannelInterceptorTest {

    private AuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new AuthChannelInterceptor();
    }

    private Message<?> createConnectMessage(Map<String, Object> sessionAttributes) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (sessionAttributes != null) {
            accessor.setSessionAttributes(sessionAttributes);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<?> createMessageWithCommand(StompCommand command) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void preSend_connectWithValidAttrs_shouldProcessWithoutException() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("email", "test@test.com");
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    @Test
    void preSend_connectMissingUserId_shouldReturnMessageUnchanged() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("email", "test@test.com");
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    @Test
    void preSend_connectMissingEmail_shouldReturnMessageUnchanged() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    @Test
    void preSend_connectNullAttrs_shouldReturnMessage() {
        var message = createConnectMessage(null);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    @Test
    void preSend_connectNullAuthorities_shouldProcessWithoutException() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("email", "test@test.com");
        attrs.put("authorities", null);
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    @Test
    void preSend_nonConnectCommand_shouldSkip() {
        var message = createMessageWithCommand(StompCommand.SUBSCRIBE);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }
}
