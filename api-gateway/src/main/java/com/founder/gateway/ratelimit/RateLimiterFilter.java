package com.founder.gateway.ratelimit;

import com.founder.gateway.error.ErrorResponseWriter;
import com.founder.gateway.error.GatewayErrorCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;

import java.util.Map;

import static com.founder.gateway.ratelimit.RateLimitProperties.*;

@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class RateLimiterFilter implements WebFilter {

    private final RateLimitService rateLimitService;
    private final RateLimitProperties properties;
    private final ErrorResponseWriter errorResponseWriter;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!properties.isEnabled()) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getPath().value();
        MatchResult match = findRoute(path);
        if (match == null) {
            return chain.filter(exchange);
        }

        String routeName = match.routeName;
        RouteLimit routeLimit = match.routeLimit;
        String key = resolveKey(exchange, routeLimit);

        return rateLimitService.isAllowed(routeName, key)
                .flatMap(allowed -> {
                    if (allowed) {
                        return chain.filter(exchange);
                    }
                    log.warn("Rate limit exceeded for route={}, key={}", routeName, key);
                    exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER,
                            String.valueOf(routeLimit.getRefillSeconds()));
                    return errorResponseWriter.write(exchange,
                            GatewayErrorCodes.RATE_LIMIT_EXCEEDED,
                            GatewayErrorCodes.RATE_LIMIT_EXCEEDED.getDescription());
                });
    }

    private MatchResult findRoute(String path) {
        Map<String, RouteLimit> routes = properties.getRoutes();
        MatchResult bestMatch = null;
        for (Map.Entry<String, RouteLimit> entry : routes.entrySet()) {
            var routeLimit = entry.getValue();
            if (pathMatcher.match(routeLimit.getPathPattern(), path)
                    && (bestMatch == null
                    || routeLimit.getPathPattern().length() > bestMatch.routeLimit.getPathPattern().length())) {
                bestMatch = new MatchResult(entry.getKey(), routeLimit);
            }
        }
        return bestMatch;
    }

    private record MatchResult(String routeName, RouteLimit routeLimit) {
    }

    private String resolveKey(ServerWebExchange exchange, RouteLimit limit) {
        if (limit.getKeyStrategy() == KeyStrategy.USER) {
            String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            if (userId != null) {
                return userId;
            }
        }
        return resolveIp(exchange);
    }

    private String resolveIp(ServerWebExchange exchange) {
        String cfIp = exchange.getRequest().getHeaders().getFirst("CF-Connecting-IP");
        if (cfIp != null && !cfIp.isBlank()) {
            return cfIp.trim();
        }
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        var address = exchange.getRequest().getRemoteAddress();
        if (address == null) return "unknown";
        var addr = address.getAddress();
        if (addr != null) return addr.getHostAddress();
        return address.getHostString();
    }
}
