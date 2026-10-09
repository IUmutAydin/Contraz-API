package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.websocket.interceptor.AuthChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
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
    void preSend_connectWithValidAttrs_shouldReturnNewAuthenticatedMessage() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isNotSameAs(message);
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertThat(accessor).isNotNull();
        Authentication authentication = (Authentication) accessor.getUser();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("1");
        assertThat(authentication.getPrincipal()).isInstanceOf(UserPrincipal.class);
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void preSend_connectWithValidAttrs_shouldPropagateAuthenticationToReturnedMessage() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 42);
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        Message<?> message = createConnectMessage(attrs);

        Message<?> result = interceptor.preSend(message, null);

        assertThat(result).isNotSameAs(message);
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertThat(accessor).isNotNull();
        assertThat(accessor.getUser()).isNotNull();
        assertThat(accessor.getUser().getName()).isEqualTo("42");
        Authentication authentication = (Authentication) accessor.getUser();
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void preSend_messageWithoutStompAccessor_shouldPassThrough() {
        Message<?> message = new org.springframework.messaging.support.GenericMessage<>(new byte[0]);

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    void preSend_connectMissingUserId_shouldReturnNull() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("email", "test@test.com");
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isNull();
    }

    @Test
    void preSend_connectWithoutEmail_shouldReturnAuthenticatedMessage() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("authorities", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isNotNull();
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertThat(accessor).isNotNull();
        assertThat(accessor.getUser()).isNotNull();
        assertThat(accessor.getUser().getName()).isEqualTo("1");
    }

    @Test
    void preSend_connectNullAttrs_shouldReturnNull() {
        var message = createConnectMessage(null);

        var result = interceptor.preSend(message, null);

        assertThat(result).isNull();
    }

    @Test
    void preSend_connectNullAuthorities_shouldReturnNewMessageWithEmptyAuthorities() {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", 1);
        attrs.put("authorities", null);
        var message = createConnectMessage(attrs);

        var result = interceptor.preSend(message, null);

        assertThat(result).isNotSameAs(message);
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertThat(accessor).isNotNull();
        Authentication authentication = (Authentication) accessor.getUser();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("1");
        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    void preSend_nonConnectCommand_shouldSkip() {
        var message = createMessageWithCommand(StompCommand.SUBSCRIBE);

        var result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }
}
