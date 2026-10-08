package com.founder.debateservice.unit.controller.presence;

import com.founder.debateservice.controller.presence.PresenceController;
import com.founder.debateservice.dto.response.presence.PresenceUserResponse;
import com.founder.debateservice.service.redis.PresenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceControllerTest {

    @Mock
    private PresenceService presenceService;

    @InjectMocks
    private PresenceController presenceController;

    @Test
    void getOnlineUsers_withUsers_shouldReturn200WithEnrichedList() {
        var user1 = new PresenceUserResponse(1, "Alice", "Smith", "alice", null, 10, "Test Debate");
        var user2 = new PresenceUserResponse(2, "Bob", "Jones", "bob", null, null, null);
        when(presenceService.getOnlineUsers()).thenReturn(List.of(user1, user2));

        var result = presenceController.getOnlineUsers();

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        var body = result.getBody();
        assertThat(body).hasSize(2);
        assertThat(body.get(0).userId()).isEqualTo(1);
        assertThat(body.get(0).firstName()).isEqualTo("Alice");
        assertThat(body.get(0).lastName()).isEqualTo("Smith");
        assertThat(body.get(0).userName()).isEqualTo("alice");
        assertThat(body.get(0).debateId()).isEqualTo(10);
        assertThat(body.get(0).debateTitle()).isEqualTo("Test Debate");
        assertThat(body.get(1).userId()).isEqualTo(2);
        assertThat(body.get(1).firstName()).isEqualTo("Bob");
        assertThat(body.get(1).debateId()).isNull();
        assertThat(body.get(1).debateTitle()).isNull();
        verify(presenceService).getOnlineUsers();
    }

    @Test
    void getOnlineUsers_empty_shouldReturn200WithEmptyList() {
        when(presenceService.getOnlineUsers()).thenReturn(List.of());

        var result = presenceController.getOnlineUsers();

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(result.getBody()).isEmpty();
        verify(presenceService).getOnlineUsers();
    }

    @Test
    void getOnlineUsers_singleUser_shouldReturn200WithSingleEntry() {
        var user = new PresenceUserResponse(5, "Charlie", "Brown", "charlie", null, 20, "Debate Title");
        when(presenceService.getOnlineUsers()).thenReturn(List.of(user));

        var result = presenceController.getOnlineUsers();

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(result.getBody()).hasSize(1);
        assertThat(result.getBody().get(0).userId()).isEqualTo(5);
        assertThat(result.getBody().get(0).debateTitle()).isEqualTo("Debate Title");
    }
}
