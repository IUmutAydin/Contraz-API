package com.founder.debateservice.unit.kafka.consumer.debate;

import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.kafka.consumer.debate.DebateWebSocketConsumer;
import com.founder.debateservice.mapper.websocket.WsMapper;
import com.founder.debateservice.websocket.dto.WsSessionPayload;
import com.founder.debateservice.websocket.dto.WsVotePayload;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import com.founder.debateservice.websocket.session.WebSocketSessionRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateWebSocketConsumerTest {

    @Mock
    private WsPublisher wsPublisher;

    @Mock
    private WsMapper wsMapper;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private DebateWebSocketConsumer consumer;

    @Test
    void handleDebateStarted_shouldPublishToDebateOnly() {
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC",
                List.of("tag1"), 10, Instant.now(), "LIVE", Instant.now(), List.of());
        var payload = new WsSessionPayload(1, "Test", null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateStarted(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_STARTED", payload);
    }

    @Test
    void handleDebateCompleted_shouldPublishToDebateOnly() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now(), "Test",
                "ONE_VS_ONE", "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "COMPLETED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateCompleted(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_COMPLETED", payload);
    }

    @Test
    void handleDebateDepleted_shouldPublishToDebateOnly() {
        var event = new DebateDepletedEvent(1, "DEPLETED", Instant.now(), "Test",
                "ONE_VS_ONE", "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "DEPLETED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateDepleted(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_DEPLETED", payload);
    }

    @Test
    void handleDebateCancelled_shouldPublishToDebateOnly() {
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE",
                "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "CANCELLED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateCancelled(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_CANCELLED", payload);
    }

    @Test
    void handleDebateUpdated_shouldPublishToDebate() {
        var event = new DebateUpdatedEvent(1, "Updated", "desc", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null,
                List.of("tag1"), false);
        var payload = new WsSessionPayload(1, "Updated", null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateUpdated(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_UPDATED", payload);
    }

    @Test
    void handleDebateDeleted_withoutLiveSubscription_shouldNotPublish() {
        var event = DebateDeletedEvent.builder().debateId(1).build();

        consumer.handleDebateDeleted(event);

        verifyNoInteractions(wsPublisher, wsMapper);
    }

    @Test
    void handleDebateDeleted_withLiveSubscription_shouldPublishWithoutActor() {
        var event = DebateDeletedEvent.builder().debateId(1).build();
        var payload = new WsSessionPayload(1, null, null, null, null, null, null, null);
        when(webSocketSessionRegistry.hasDebate(1)).thenReturn(true);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateDeleted(event);

        verify(wsPublisher).publishToDebate(1, "DEBATE_DELETED", payload);
    }

    @Test
    void handleParticipantJoined_shouldPublishToDebate() {
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "ACCEPTED");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                null, null, null);
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantJoined(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_JOINED", response);
    }

    @Test
    void handleParticipantJoinRequested_shouldPublishToDebate() {
        var event = new ParticipantJoinRequestedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED", List.of(10), "Test Debate");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantJoinRequested(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_JOIN_REQUESTED", response);
    }

    @Test
    void handleParticipantAccepted_shouldPublishToDebateOnly() {
        var event = new ParticipantAcceptedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "ACCEPTED", "Test Debate");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                null, null, null);
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantAccepted(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_ACCEPTED", response);
    }

    @Test
    void participantDeclined_shouldNotPublishFromDebateService() {
        var declined = new ParticipantDeclinedEvent(1, 10, 20, "OBSERVER", "PARTICIPANT", "DECLINED",
                "John", "Doe", "johndoe", "picture-20", List.of(10), "Test Debate");

        consumer.handleParticipantDeclined(declined);

        verifyNoInteractions(wsPublisher, wsMapper);
    }

    @Test
    void handleParticipantLeft_shouldPublishMappedResponse() {
        var event = new ParticipantLeftEvent(5, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");
        var response = new ParticipantResponse(5,
                new ParticipantResponse.UserInfo(20, "Jane", "Doe", "janedoe", "picture-20"),
                "OBSERVER", "PARTICIPANT", "LEFT");
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantLeft(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_LEFT", response);
        verify(webSocketSessionRegistry).close(20, 10, CloseStatus.NORMAL);
    }

    @Test
    void handleParticipantUnkicked_shouldPublishObserverSide() {
        var event = new ParticipantUnkickedEvent(7, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");
        var response = new ParticipantResponse(7,
                new ParticipantResponse.UserInfo(20, "Jane", "Doe", "janedoe", "picture-20"),
                "OBSERVER", "PARTICIPANT", "LEFT");
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantUnkicked(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_UNKICKED", response);
    }

    @Test
    void handleParticipantKicked_shouldPublishToDebateOnly() {
        var event = new ParticipantKickedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "KICKED", "Test Debate");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                null, null, null);
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);

        consumer.handleParticipantKicked(event);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_KICKED", response);
        verify(webSocketSessionRegistry).close(20, 10, CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void handleParticipantLeft_shouldPassDebateIdToSessionRegistry() {
        var event = new ParticipantLeftEvent(5, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");

        consumer.handleParticipantLeft(event);

        verify(wsPublisher).publishToDebate(eq(10), eq("PARTICIPANT_LEFT"), org.mockito.ArgumentMatchers.any());
        verify(webSocketSessionRegistry).close(20, 10, CloseStatus.NORMAL);
    }

    @Test
    void handleParticipantRoleAndSideChanges_shouldPublishToDebateOnly() {
        var assigned = new ParticipantModeratorAssignedEvent(1, 10, 20, "John", "Doe",
                "johndoe", "picture-20", "FOR", "MODERATOR", "ACCEPTED", "Test Debate");
        var removed = new ParticipantModeratorRemovedEvent(1, 10, 20, "John", "Doe",
                "johndoe", "picture-20", "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate");
        var sideChanged = new ParticipantSideChangedEvent(1, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate");
        var assignedPayload = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                "FOR", "MODERATOR", "ACCEPTED");
        var removedPayload = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                "FOR", "PARTICIPANT", "ACCEPTED");
        var sidePayload = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                "OBSERVER", "FOR", "PARTICIPANT", "ACCEPTED");
        when(wsMapper.toParticipantResponse(assigned)).thenReturn(assignedPayload);
        when(wsMapper.toParticipantResponse(removed)).thenReturn(removedPayload);
        when(wsMapper.toParticipantResponse(sideChanged)).thenReturn(sidePayload);

        consumer.handleParticipantModeratorAssigned(assigned);
        consumer.handleParticipantModeratorRemoved(removed);
        consumer.handleParticipantSideChanged(sideChanged);

        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_MODERATOR_ASSIGNED", assignedPayload);
        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_MODERATOR_REMOVED", removedPayload);
        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_SIDE_CHANGED", sidePayload);
    }

    @Test
    void handleVoteOpened_shouldPublishPayload() {
        var event = new VoteOpenedEvent(10, "OPEN", Instant.parse("2026-07-01T12:00:00Z"));
        var payload = new WsVotePayload(10, "OPEN", event.voteEndsAt());
        when(wsMapper.toWsVotePayload(event)).thenReturn(payload);

        consumer.handleVoteOpened(event);

        verify(wsPublisher).publishToDebate(10, "VOTE_OPENED", payload);
        assertThat(payload.voteEndsAt()).isEqualTo(event.voteEndsAt());
    }

    @Test
    void unknown_shouldNotPublish() {
        consumer.unknown(new Object());

        verifyNoInteractions(wsPublisher, wsMapper);
    }
}
