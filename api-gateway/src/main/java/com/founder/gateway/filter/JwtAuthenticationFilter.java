package com.founder.gateway.filter;

import com.founder.gateway.error.ErrorResponseWriter;
import com.founder.gateway.error.GatewayErrorCodes;
import com.founder.gateway.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@Order(1)
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "gateway.jwt.enabled", havingValue = "true", matchIfMissing = true)
public class JwtAuthenticationFilter implements WebFilter {

    private final JwtService jwtService;
    private final ErrorResponseWriter errorResponseWriter;

    @Value("${gateway.secret}")
    private String gatewaySecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        if (path.startsWith("/api/v1/auth/") ||
            path.startsWith("/swagger-ui") ||
            path.startsWith("/v3/api-docs") ||
            path.startsWith("/actuator")) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return errorResponseWriter.write(exchange,
                    GatewayErrorCodes.AUTHENTICATION_REQUIRED);
        }

        String token = authHeader.substring(7);

        if (!jwtService.isTokenValid(token)) {
            return errorResponseWriter.write(exchange,
                    GatewayErrorCodes.INVALID_TOKEN);
        }

        Integer userId = jwtService.extractUserId(token);
        List<String> authorities = jwtService.extractClaim(token, claims -> claims.get("authorities", List.class));
        String roles = String.join(",", authorities);

        ServerWebExchange mutated = exchange.mutate()
                .request(builder -> builder
                        .headers(headers -> {
                            headers.remove("X-User-Email");
                            headers.set("X-User-Id", userId.toString());
                            headers.set("X-User-Roles", roles);
                            headers.set("X-Gateway-Secret", gatewaySecret);
                        })
                )
                .build();

        return chain.filter(mutated);
    }
}
