package com.founder.debateservice.unit.websocket;

import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.websocket.interceptor.DebateSubscriptionAuthorizationInterceptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.GenericMessage;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;

@ExtendWith(MockitoExtension.class)
class DebateSubscriptionAuthorizationInterceptorTest {

    @Mock
    private DebateDocumentHelper debateDocumentHelper;

    @InjectMocks
    private DebateSubscriptionAuthorizationInterceptor interceptor;

    @Test
    void preSend_exactDebateTopicWithAuthorizedPrincipal_shouldAllowAndCheckReadAccess() {
        Message<?> message = subscribe("/topic/debate/42", "10");

        Message<?> result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
        verify(debateDocumentHelper).ensureReadAccess(42, 10);
    }

    @Test
    void preSend_blockedCreatorDebate_shouldFailClosed() {
        Message<?> message = subscribe("/topic/debate/42", "10");
        doThrow(new DebateException(DEBATE_ACCESS_FORBIDDEN)).when(debateDocumentHelper).ensureReadAccess(42, 10);

        Message<?> result = interceptor.preSend(message, null);

        assertThat(result).isNull();
    }

    @Test
    void preSend_userNotificationDestination_shouldRejectWithoutDatabaseAccess() {
        Message<?> message = subscribe("/user/queue/notifications", "10");

        Message<?> result = interceptor.preSend(message, null);

        assertThat(result).isNull();
        verify(debateDocumentHelper, never()).ensureReadAccess(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void preSend_missingPrincipalOrDestination_shouldFailClosedWithoutDatabaseAccess() {
        Message<?> noPrincipal = subscribe("/topic/debate/42", null);
        Message<?> noDestination = subscribe(null, "10");

        assertThat(interceptor.preSend(noPrincipal, null)).isNull();
        assertThat(interceptor.preSend(noDestination, null)).isNull();
        verify(debateDocumentHelper, never()).ensureReadAccess(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void preSend_wildcardResolvedQueueAndArbitraryDestinations_shouldFailClosedWithoutDatabaseAccess() {
        for (String destination : List.of("/topic/debate/**", "/queue/**", "/queue/notifications-user10", "/topic/other", "/app/anything")) {
            assertThat(interceptor.preSend(subscribe(destination, "10"), null)).isNull();
        }

        verify(debateDocumentHelper, never()).ensureReadAccess(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void preSend_malformedZeroNegativeOrOverflowIdentifiers_shouldFailClosedWithoutDatabaseAccess() {
        for (String destination : List.of("/topic/debate/0", "/topic/debate/-1", "/topic/debate/2147483648", "/topic/debate/abc")) {
            assertThat(interceptor.preSend(subscribe(destination, "10"), null)).isNull();
        }
        assertThat(interceptor.preSend(subscribe("/topic/debate/42", "0"), null)).isNull();
        assertThat(interceptor.preSend(subscribe("/topic/debate/42", "-1"), null)).isNull();
        assertThat(interceptor.preSend(subscribe("/topic/debate/42", "2147483648"), null)).isNull();

        verify(debateDocumentHelper, never()).ensureReadAccess(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void preSend_nonSubscribeMessage_shouldPassThroughWithoutDatabaseAccess() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        Message<?> message = new GenericMessage<>(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
        verify(debateDocumentHelper, never()).ensureReadAccess(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    private Message<?> subscribe(String destination, String principalName) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        if (principalName != null) {
            accessor.setUser(new UsernamePasswordAuthenticationToken(principalName, null, List.of()));
        }
        return new GenericMessage<>(new byte[0], accessor.getMessageHeaders());
    }
}
