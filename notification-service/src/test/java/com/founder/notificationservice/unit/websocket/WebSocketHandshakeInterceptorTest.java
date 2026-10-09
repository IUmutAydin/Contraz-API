package com.founder.notificationservice.unit.websocket;

import com.founder.notificationservice.websocket.interceptor.WebSocketHandshakeInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

class WebSocketHandshakeInterceptorTest {

    private WebSocketHandshakeInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketHandshakeInterceptor();
        ReflectionTestUtils.setField(interceptor, "gatewaySecret", "test-secret");
    }

    @Test
    void beforeHandshake_validGatewayAndUserHeaders_shouldAccept() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Gateway-Secret", "test-secret");
        request.addHeader("X-User-Id", "42");
        request.addHeader("X-User-Email", "user@example.com");
        request.addHeader("X-User-Roles", "ADMIN,USER");
        var attributes = new HashMap<String, Object>();

        var result = interceptor.beforeHandshake(
                new ServletServerHttpRequest(request), null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).containsEntry("userId", 42)
                .doesNotContainKey("email");
        assertThat(attributes.get("authorities")).isNotNull();
    }

    @Test
    void beforeHandshake_invalidSecret_shouldReject() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Gateway-Secret", "wrong-secret");
        request.addHeader("X-User-Id", "42");
        request.addHeader("X-User-Email", "user@example.com");

        assertThat(interceptor.beforeHandshake(
                new ServletServerHttpRequest(request), null, null, new HashMap<>())).isFalse();
    }

    @Test
    void beforeHandshake_missingEmailHeader_shouldAccept() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Gateway-Secret", "test-secret");
        request.addHeader("X-User-Id", "42");
        var attributes = new HashMap<String, Object>();

        var result = interceptor.beforeHandshake(
                new ServletServerHttpRequest(request), null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).containsEntry("userId", 42)
                .doesNotContainKey("email");
    }
}
