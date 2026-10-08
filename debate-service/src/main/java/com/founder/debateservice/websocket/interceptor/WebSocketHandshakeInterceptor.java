package com.founder.debateservice.websocket.interceptor;

import com.founder.debateservice.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketHandshakeInterceptor implements HandshakeInterceptor {

    @Value("${gateway.secret}")
    private String gatewaySecret;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            return false;
        }

        var httpRequest = servletRequest.getServletRequest();
        var secret = httpRequest.getHeader("X-Gateway-Secret");

        if (secret == null || !secret.equals(gatewaySecret)) {
            log.warn("WebSocket handshake rejected: invalid gateway secret");
            return false;
        }

        var userId = parseInteger(httpRequest.getHeader("X-User-Id"));
        var email = httpRequest.getHeader("X-User-Email");
        var roles = httpRequest.getHeader("X-User-Roles");

        if (userId == null || email == null) {
            log.warn("WebSocket handshake rejected: missing user headers");
            return false;
        }

        var authorities = parseRoles(roles);
        attributes.put("userId", userId);
        attributes.put("email", email);
        attributes.put("authorities", authorities);

        log.debug("WebSocket handshake accepted for userId={}", userId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }

    private Integer parseInteger(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<SimpleGrantedAuthority> parseRoles(String roles) {
        if (roles == null || roles.isBlank()) return List.of();
        return java.util.Arrays.stream(roles.split(","))
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .map(SimpleGrantedAuthority::new)
                .toList();
    }
}
