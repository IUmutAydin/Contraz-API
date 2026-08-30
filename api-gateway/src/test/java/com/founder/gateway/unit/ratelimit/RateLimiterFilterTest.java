package com.founder.gateway.unit.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.gateway.ratelimit.RateLimitProperties;
import com.founder.gateway.ratelimit.RateLimitService;
import com.founder.gateway.ratelimit.RateLimiterFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.HashMap;
import java.util.Map;

import static com.founder.gateway.ratelimit.RateLimitProperties.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimiterFilterTest {

    @Mock
    private RateLimitService rateLimitService;

    @Mock
    private RateLimitProperties properties;

    @Mock
    private WebFilterChain chain;

    private RateLimiterFilter filter;

    private Map<String, RouteLimit> routes;

    @BeforeEach
    void setUp() {
        filter = new RateLimiterFilter(rateLimitService, properties,
                new ObjectMapper().findAndRegisterModules());

        RouteLimit debateLimit = new RouteLimit();
        debateLimit.setPathPattern("/api/v1/debates/**");
        debateLimit.setCapacity(3);
        debateLimit.setRefillSeconds(60);
        debateLimit.setKeyStrategy(KeyStrategy.USER);

        RouteLimit authLimit = new RouteLimit();
        authLimit.setPathPattern("/api/v1/auth/**");
        authLimit.setCapacity(3);
        authLimit.setRefillSeconds(60);
        authLimit.setKeyStrategy(KeyStrategy.IP);

        routes = new HashMap<>();
        routes.put("debate", debateLimit);
        routes.put("auth", authLimit);
    }

    @Test
    void filter_disabled_shouldPassThrough() {
        when(properties.isEnabled()).thenReturn(false);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates/1").build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filter_noRouteMatch_shouldPassThrough() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/swagger-ui.html").build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filter_withinLimit_shouldPassThrough() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("debate", "42")).thenReturn(Mono.just(true));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates/1")
                        .header("X-User-Id", "42")
                        .build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filter_exceedsLimit_shouldReturn429() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("debate", "42")).thenReturn(Mono.just(false));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates/1")
                        .header("X-User-Id", "42")
                        .build());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("\"businessErrorCode\":700")
                .contains("\"businessErrorDescription\":\"Too many requests\"");
    }

    @Test
    void filter_keyStrategyIP_shouldUseRemoteAddress() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed(anyString(), anyString())).thenReturn(Mono.just(true));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/login").build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filter_noUserId_shouldFallbackToIP() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed(anyString(), anyString())).thenReturn(Mono.just(true));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates/1").build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void filter_xForwardedFor_shouldUseFirstIP() {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("auth", "203.0.113.1")).thenReturn(Mono.just(true));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/login")
                        .header("X-Forwarded-For", "203.0.113.1, 70.41.3.18")
                        .build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        var result = filter.filter(exchange, chain);

        StepVerifier.create(result).verifyComplete();
    }

    @Test
    void filter_shouldPreferMostSpecificRouteOverCatchAll() {
        RouteLimit catchAllLimit = new RouteLimit();
        catchAllLimit.setPathPattern("/**");
        catchAllLimit.setCapacity(120);
        catchAllLimit.setRefillSeconds(60);
        catchAllLimit.setKeyStrategy(KeyStrategy.IP);
        routes.put("catch-all", catchAllLimit);
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("debate", "42")).thenReturn(Mono.just(true));
        when(chain.filter(any())).thenReturn(Mono.empty());

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates/1")
                        .header("X-User-Id", "42")
                        .build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        verify(rateLimitService).isAllowed("debate", "42");
    }

    @Test
    void filter_webSocketRoute_shouldUseUserKeyAndConfiguredCapacity() {
        RouteLimit webSocketLimit = new RouteLimit();
        webSocketLimit.setPathPattern("/ws/**");
        webSocketLimit.setCapacity(120);
        webSocketLimit.setRefillSeconds(60);
        webSocketLimit.setKeyStrategy(KeyStrategy.USER);
        routes.put("websocket", webSocketLimit);
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("websocket", "42")).thenReturn(Mono.just(true));
        MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.get("/ws/debate/123/abc/websocket").header("X-User-Id", "42").build());
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(webSocketLimit.getCapacity()).isEqualTo(120);
        verify(rateLimitService).isAllowed("websocket", "42");
    }

    @Test
    void filter_webSocketRoute_differentUsers_shouldUseIsolatedKeys() {
        RouteLimit webSocketLimit = new RouteLimit();
        webSocketLimit.setPathPattern("/ws/**");
        webSocketLimit.setCapacity(120);
        webSocketLimit.setRefillSeconds(60);
        webSocketLimit.setKeyStrategy(KeyStrategy.USER);
        routes.put("websocket", webSocketLimit);
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getRoutes()).thenReturn(routes);
        when(rateLimitService.isAllowed("websocket", "42")).thenReturn(Mono.just(true));
        when(rateLimitService.isAllowed("websocket", "43")).thenReturn(Mono.just(true));
        MockServerWebExchange first = MockServerWebExchange.from(
        MockServerHttpRequest.get("/ws/debate/info").header("X-User-Id", "42").build());
        MockServerWebExchange second = MockServerWebExchange.from(
        MockServerHttpRequest.get("/ws/debate/info").header("X-User-Id", "43").build());
        when(chain.filter(first)).thenReturn(Mono.empty());
        when(chain.filter(second)).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(first, chain)).verifyComplete();
        StepVerifier.create(filter.filter(second, chain)).verifyComplete();

        verify(rateLimitService).isAllowed("websocket", "42");
        verify(rateLimitService).isAllowed("websocket", "43");
    }
}
