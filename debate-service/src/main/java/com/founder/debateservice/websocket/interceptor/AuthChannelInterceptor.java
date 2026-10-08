package com.founder.debateservice.websocket.interceptor;

import com.founder.debateservice.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuthChannelInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var originalAccessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (originalAccessor == null || !StompCommand.CONNECT.equals(originalAccessor.getCommand())) {
            return message;
        }

        var accessor = StompHeaderAccessor.wrap(message);
        var attrs = accessor.getSessionAttributes();
        if (attrs == null) {
            log.warn("STOMP CONNECT rejected: no session attributes");
            return null;
        }

        Integer userId = (Integer) attrs.get("userId");
        String email = (String) attrs.get("email");
        @SuppressWarnings("unchecked")
        var authorities = (List<SimpleGrantedAuthority>) attrs.get("authorities");

        if (userId == null || email == null) {
            log.warn("STOMP CONNECT rejected: missing user identity");
            return null;
        }

        var principal = new UserPrincipal(userId, email,
                authorities != null ? authorities : List.of());
        var auth = new UsernamePasswordAuthenticationToken(principal, null,
                principal.authorities());
        accessor.setUser(auth);

        log.debug("STOMP CONNECT authenticated userId={}", userId);

        return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
    }
}
