package com.founder.gateway.filter;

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

        if (path.startsWith("/ws/")) {
            String token = exchange.getRequest().getQueryParams().getFirst("token");
            if (token == null || !jwtService.isTokenValid(token)) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
            String email = jwtService.extractUsername(token);
            Integer userId = jwtService.extractClaim(token, claims -> claims.get("userId", Integer.class));
            List<String> authorities = jwtService.extractClaim(token, claims -> claims.get("authorities", List.class));
            String roles = String.join(",", authorities);
            ServerWebExchange mutated = exchange.mutate()
                    .request(builder -> builder
                            .header("X-User-Id", userId != null ? userId.toString() : null)
                            .header("X-User-Email", email)
                            .header("X-User-Roles", roles)
                            .header("X-Gateway-Secret", gatewaySecret)
                    )
                    .build();
            return chain.filter(mutated);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        if (!jwtService.isTokenValid(token)) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String email = jwtService.extractUsername(token);
        Integer userId = jwtService.extractClaim(token, claims -> claims.get("userId", Integer.class));
        List<String> authorities = jwtService.extractClaim(token, claims -> claims.get("authorities", List.class));
        String roles = String.join(",", authorities);

        ServerWebExchange mutated = exchange.mutate()
                .request(builder -> builder
                        .header("X-User-Id", userId != null ? userId.toString() : null)
                        .header("X-User-Email", email)
                        .header("X-User-Roles", roles)
                        .header("X-Gateway-Secret", gatewaySecret)
                )
                .build();

        return chain.filter(mutated);
    }
}
