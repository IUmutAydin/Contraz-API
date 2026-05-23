package com.founder.debateapp.websocket.interceptor;

import com.founder.debateapp.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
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
        var accessor = StompHeaderAccessor.wrap(message);

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            var attrs = accessor.getSessionAttributes();
            if (attrs == null) {
                log.warn("STOMP CONNECT rejected: no session attributes");
                return message;
            }

            Integer userId = (Integer) attrs.get("userId");
            String email = (String) attrs.get("email");
            @SuppressWarnings("unchecked")
            var authorities = (List<SimpleGrantedAuthority>) attrs.get("authorities");

            if (userId == null || email == null) {
                log.warn("STOMP CONNECT rejected: missing user identity");
                return message;
            }

            var principal = new UserPrincipal(userId, email,
                    authorities != null ? authorities : List.of());
            var auth = new UsernamePasswordAuthenticationToken(principal, null,
                    principal.authorities());
            accessor.setUser(auth);

            log.debug("STOMP CONNECT authenticated userId={}", userId);
        }

        return message;
    }
}
