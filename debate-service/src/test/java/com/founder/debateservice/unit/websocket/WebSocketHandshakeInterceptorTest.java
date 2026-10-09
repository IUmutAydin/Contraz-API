package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.websocket.interceptor.WebSocketHandshakeInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class WebSocketHandshakeInterceptorTest {

    private static final String VALID_SECRET = "test-secret";
    private static final String VALID_USER_ID = "42";
    private static final String VALID_EMAIL = "test@test.com";
    private static final String VALID_ROLES = "ADMIN";

    private WebSocketHandshakeInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketHandshakeInterceptor();
        ReflectionTestUtils.setField(interceptor, "gatewaySecret", VALID_SECRET);
    }

    private MockHttpServletRequest createRequest(String secret, String userId, String email, String roles) {
        var request = new MockHttpServletRequest();
        if (secret != null) request.addHeader("X-Gateway-Secret", secret);
        if (userId != null) request.addHeader("X-User-Id", userId);
        if (email != null) request.addHeader("X-User-Email", email);
        if (roles != null) request.addHeader("X-User-Roles", roles);
        return request;
    }

    @Test
    void beforeHandshake_validHeaders_shouldAcceptAndPopulateAttributes() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).containsEntry("userId", 42);
        assertThat(attributes).doesNotContainKey("email");
        assertThat(attributes.get("authorities")).isInstanceOf(List.class);
    }

    @Test
    void beforeHandshake_invalidSecret_shouldReject() {
        var servletRequest = createRequest("wrong-secret", VALID_USER_ID, VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isFalse();
        assertThat(attributes).isEmpty();
    }

    @Test
    void beforeHandshake_missingSecret_shouldReject() {
        var servletRequest = createRequest(null, VALID_USER_ID, VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isFalse();
    }

    @Test
    void beforeHandshake_missingUserId_shouldReject() {
        var servletRequest = createRequest(VALID_SECRET, null, VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isFalse();
    }

    @Test
    void beforeHandshake_missingEmail_shouldAccept() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, null, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).containsEntry("userId", 42);
        assertThat(attributes).doesNotContainKey("email");
    }

    @Test
    void beforeHandshake_nonServletRequest_shouldReject() {
        ServerHttpRequest request = mock(ServerHttpRequest.class);

        boolean result = interceptor.beforeHandshake(request, null, null, new HashMap<>());

        assertThat(result).isFalse();
    }

    @Test
    void beforeHandshake_rolesWithComma_shouldParseMultipleRoles() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, "ADMIN,USER");
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        List<SimpleGrantedAuthority> authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        assertThat(authorities).hasSize(2);
        assertThat(authorities).extracting("authority").containsExactly("ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    void beforeHandshake_rolesWithExistingPrefix_shouldNotDuplicate() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, "ROLE_ADMIN");
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        List<SimpleGrantedAuthority> authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        assertThat(authorities).hasSize(1);
        assertThat(authorities.get(0).getAuthority()).isEqualTo("ROLE_ADMIN");
    }

    @Test
    void beforeHandshake_nullRoles_shouldSetEmptyAuthorities() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, null);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        List<SimpleGrantedAuthority> authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        assertThat(authorities).isEmpty();
    }

    @Test
    void beforeHandshake_blankRoles_shouldSetEmptyAuthorities() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, "");
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        List<SimpleGrantedAuthority> authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        assertThat(authorities).isEmpty();
    }

    @Test
    void beforeHandshake_invalidUserId_shouldReject() {
        var servletRequest = createRequest(VALID_SECRET, "abc", VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isFalse();
    }

    @Test
    void beforeHandshake_blankUserId_shouldReject() {
        var servletRequest = createRequest(VALID_SECRET, " ", VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isFalse();
    }

    @Test
    void afterHandshake_shouldDoNothing() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);

        interceptor.afterHandshake(request, null, null, null);
    }

    @Test
    void beforeHandshake_blankEmail_shouldAccept() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, "   ", VALID_ROLES);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).doesNotContainKey("email");
    }

    @Test
    void beforeHandshake_validMinimalHeaders_noRoles_shouldAccept() {
        var servletRequest = createRequest(VALID_SECRET, VALID_USER_ID, VALID_EMAIL, null);
        var request = new ServletServerHttpRequest(servletRequest);
        Map<String, Object> attributes = new HashMap<>();

        boolean result = interceptor.beforeHandshake(request, null, null, attributes);

        assertThat(result).isTrue();
        assertThat(attributes).containsEntry("userId", 42);
        assertThat(attributes).doesNotContainKey("email");
        @SuppressWarnings("unchecked")
        List<SimpleGrantedAuthority> authorities = (List<SimpleGrantedAuthority>) attributes.get("authorities");
        assertThat(authorities).isEmpty();
    }
}
