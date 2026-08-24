package com.founder.notificationservice.websocket.interceptor;

import com.founder.notificationservice.security.UserPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class AuthChannelInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var originalAccessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (originalAccessor == null || !StompCommand.CONNECT.equals(originalAccessor.getCommand())) {
            return message;
        }

        var accessor = StompHeaderAccessor.wrap(message);
        var attributes = accessor.getSessionAttributes();
        if (attributes == null) {
            log.warn("STOMP CONNECT rejected: no session attributes");
            return null;
        }

        Integer userId = (Integer) attributes.get("userId");
        String email = (String) attributes.get("email");
        @SuppressWarnings("unchecked")
        var authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        if (userId == null || email == null) {
            log.warn("STOMP CONNECT rejected: missing user identity");
            return null;
        }

        var principal = new UserPrincipal(userId, email,
                authorities != null ? authorities : List.of());
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.authorities());
        accessor.setUser(authentication);
        log.debug("STOMP CONNECT authenticated userId={}", userId);
        return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
    }
}
