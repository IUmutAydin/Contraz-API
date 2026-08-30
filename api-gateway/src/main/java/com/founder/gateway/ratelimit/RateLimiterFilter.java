package com.founder.gateway.ratelimit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.gateway.exception.handler.ExceptionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;

import java.util.Map;

import static com.founder.gateway.exception.handler.BusinessErrorCodes.RATE_LIMIT_EXCEEDED;
import static com.founder.gateway.ratelimit.RateLimitProperties.*;

@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class RateLimiterFilter implements WebFilter {

    private final RateLimitService rateLimitService;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;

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
                    exchange.getResponse().setStatusCode(RATE_LIMIT_EXCEEDED.getHttpStatus());
                    exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER,
                            String.valueOf(routeLimit.getRefillSeconds()));
                    exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    var response = ExceptionResponse.builder()
                            .timestamp(java.time.Instant.now())
                            .businessErrorCode(RATE_LIMIT_EXCEEDED.getCode())
                            .businessErrorDescription(RATE_LIMIT_EXCEEDED.getDescription())
                            .error(RATE_LIMIT_EXCEEDED.getDescription())
                            .build();
                    try {
                        var body = objectMapper.writeValueAsBytes(response);
                        exchange.getResponse().getHeaders().setContentLength(body.length);
                        return exchange.getResponse().writeWith(
                                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
                    } catch (JsonProcessingException exception) {
                        log.error("Failed to serialize rate limit response", exception);
                        return exchange.getResponse().setComplete();
                    }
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
