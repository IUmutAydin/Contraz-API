package com.founder.gateway.unit.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.founder.gateway.error.ErrorResponseWriter;
import com.founder.gateway.error.ErrorResponseFactory;
import com.founder.gateway.filter.JwtAuthenticationFilter;
import com.founder.gateway.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    private ErrorResponseWriter errorResponseWriter;

    @Mock
    private WebFilterChain chain;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        errorResponseWriter = new ErrorResponseWriter(
                new ObjectMapper().registerModule(new JavaTimeModule()),
                new ErrorResponseFactory());
        filter = new JwtAuthenticationFilter(jwtService, errorResponseWriter);
        ReflectionTestUtils.setField(filter, "gatewaySecret", "trusted-secret");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/ws/debate",
            "/ws/debate/info",
            "/ws/debate/123/abc/websocket",
            "/ws/notifications",
            "/ws/notifications/info",
            "/ws/notifications/123/abc/websocket"
    })
    void filter_validBearerOnWebSocketPath_shouldAuthenticateAndOverwriteTrustedHeaders(String path) {
        String token = "valid-token";
        when(jwtService.isTokenValid(token)).thenReturn(true);
        when(jwtService.extractUsername(token)).thenReturn("user@example.com");
        when(jwtService.extractClaim(eq(token), any())).thenReturn(42, List.of("ROLE_USER", "ROLE_ADMIN"));
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "untrusted")
                .header("X-User-Email", "untrusted@example.com")
                .header("X-User-Roles", "ROLE_ROOT")
                .header("X-Gateway-Secret", "untrusted-secret")
                .build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        HttpHeaders headers = captor.getValue().getRequest().getHeaders();
        assertThat(headers.getFirst("X-User-Id")).isEqualTo("42");
        assertThat(headers.getFirst("X-User-Email")).isEqualTo("user@example.com");
        assertThat(headers.getFirst("X-User-Roles")).isEqualTo("ROLE_USER,ROLE_ADMIN");
        assertThat(headers.getFirst("X-Gateway-Secret")).isEqualTo("trusted-secret");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Basic abc", "Bearer"})
    void filter_missingOrMalformedAuthorizationOnWebSocketPath_shouldReturnUnauthorized(String authorization) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/ws/debate");
        if (!authorization.isEmpty()) {
            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(request.build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_invalidOrExpiredTokenOnSockJsTransport_shouldReturnUnauthorized() {
        when(jwtService.isTokenValid("expired-token")).thenReturn(false);
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/ws/debate/123/abc/xhr")
                .header(HttpHeaders.AUTHORIZATION, "Bearer expired-token")
                .build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void filter_queryTokenWithoutAuthorizationOnWebSocketPath_shouldReturnUnauthorized() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/ws/debate?token=valid-token").build());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(jwtService, never()).isTokenValid(any());
    }
}
