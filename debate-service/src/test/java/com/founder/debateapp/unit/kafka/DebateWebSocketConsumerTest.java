package com.founder.debateapp.unit.kafka;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.event.*;
import com.founder.debateapp.kafka.consumer.DebateWebSocketConsumer;
import com.founder.debateapp.mapper.WsMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.websocket.dto.WsNotification;
import com.founder.debateapp.websocket.dto.WsSessionPayload;
import com.founder.debateapp.websocket.dto.WsVotePayload;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateWebSocketConsumerTest {

    @Mock private WsPublisher wsPublisher;
    @Mock private WsMapper wsMapper;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateParticipantRepository participantRepository;

    @InjectMocks private DebateWebSocketConsumer consumer;

    @Test
    void handleDebateStarted_shouldPublishToDebateAndNotifyAccepted() {
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC",
                List.of("tag1"), 10, Instant.now(), "LIVE", Instant.now(), List.of());
        var payload = new WsSessionPayload(1, "Test", null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);
        when(participantRepository.findAcceptedUserIdsByDebateId(1))
                .thenReturn(List.of(20, 30));

        consumer.handleDebateStarted(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_STARTED", payload);
        verify(participantRepository).findAcceptedUserIdsByDebateId(1);
        verify(wsPublisher).notifyUsers(List.of(20, 30), "DEBATE_STARTED", 1, payload);
    }

    @Test
    void handleDebateCompleted_shouldPublishToDebateAndNotifyAccepted() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "COMPLETED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);
        when(participantRepository.findAcceptedUserIdsByDebateId(1))
                .thenReturn(List.of(20, 30));

        consumer.handleDebateCompleted(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_COMPLETED", payload);
        verify(participantRepository).findAcceptedUserIdsByDebateId(1);
        verify(wsPublisher).notifyUsers(List.of(20, 30), "DEBATE_COMPLETED", 1, payload);
    }

    @Test
    void handleDebateDepleted_shouldPublishToDebateAndNotifyAccepted() {
        var event = new DebateDepletedEvent(1, "DEPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "DEPLETED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);
        when(participantRepository.findAcceptedUserIdsByDebateId(1))
                .thenReturn(List.of(20, 30));

        consumer.handleDebateDepleted(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_DEPLETED", payload);
        verify(participantRepository).findAcceptedUserIdsByDebateId(1);
        verify(wsPublisher).notifyUsers(List.of(20, 30), "DEBATE_DEPLETED", 1, payload);
    }

    @Test
    void handleDebateCancelled_shouldPublishToDebateAndNotifyAccepted() {
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(20, 30));
        var payload = new WsSessionPayload(1, null, "CANCELLED", null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);
        when(participantRepository.findAcceptedUserIdsByDebateId(1))
                .thenReturn(List.of(20, 30));

        consumer.handleDebateCancelled(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_CANCELLED", payload);
        verify(participantRepository).findAcceptedUserIdsByDebateId(1);
        verify(wsPublisher).notifyUsers(List.of(20, 30), "DEBATE_CANCELLED", 1, payload);
    }

    @Test
    void handleDebateStarted_noAcceptedUsers_shouldNotNotifyUsers() {
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC",
                List.of("tag1"), 10, Instant.now(), "LIVE", Instant.now(), List.of());
        var payload = new WsSessionPayload(1, "Test", null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);
        when(participantRepository.findAcceptedUserIdsByDebateId(1))
                .thenReturn(List.of());

        consumer.handleDebateStarted(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_STARTED", payload);
        verify(participantRepository).findAcceptedUserIdsByDebateId(1);
        verify(wsPublisher, never()).notifyUsers(any(), any(), any(), any());
    }

    @Test
    void handleDebateUpdated_shouldPublishToDebate() {
        var event = new DebateUpdatedEvent(1, "Updated", "desc", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null,
                List.of("tag1"), false);
        var payload = new WsSessionPayload(1, "Updated", null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateUpdated(event);

        verify(wsMapper).toSessionPayload(event);
        verify(wsPublisher).publishToDebate(1, "DEBATE_UPDATED", payload);
    }

    @Test
    void handleDebateDeleted_shouldPublishToDebate() {
        var event = new DebateDeletedEvent(1);
        var payload = new WsSessionPayload(1, null, null, null, null, null, null, null);
        when(wsMapper.toSessionPayload(event)).thenReturn(payload);

        consumer.handleDebateDeleted(event);

        verify(wsMapper).toSessionPayload(event);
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

        verify(wsMapper).toParticipantResponse(event);
        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_JOINED", response);
    }

    @Test
    void handleParticipantAccepted_shouldPublishAndNotifyUser() {
        var event = new ParticipantAcceptedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "ACCEPTED",
                "Test Debate");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                null, null, null);
        var notification = new WsNotification(1, 20, null, null, null, null, null, "ACCEPTED");
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantAccepted(event);

        verify(wsMapper).toParticipantResponse(event);
        verify(wsMapper).toNotification(event);
        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_ACCEPTED", response);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_ACCEPTED", 10, notification);
    }

    @Test
    void handleParticipantInvited_shouldNotifyUserOnly() {
        var event = new ParticipantInvitedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "INVITED",
                "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, null, null, "INVITED");
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantInvited(event);

        verify(wsMapper).toNotification(event);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_INVITED", 10, notification);
        verify(wsPublisher, never()).publishToDebate(any(), any(), any());
    }

    @Test
    void handleParticipantJoinRequested_shouldNotifyAllMods() {
        var event = new ParticipantJoinRequestedEvent(1, 10, 20, "John", "Doe", "johndoe",
                null, "OBSERVER", "PARTICIPANT", "REQUESTED",
                List.of(10, 20), "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, null, null, "REQUESTED");
        when(wsMapper.toNotification(event)).thenReturn(notification);
        when(participantCacheService.getCreatorAndModeratorIds(10))
                .thenReturn(List.of(10, 20));

        consumer.handleParticipantJoinRequested(event);

        verify(wsMapper).toNotification(event);
        verify(participantCacheService).getCreatorAndModeratorIds(10);
        verify(wsPublisher).notifyUser(10, "PARTICIPANT_JOIN_REQUESTED", 10, notification);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_JOIN_REQUESTED", 10, notification);
        verify(wsPublisher, never()).publishToDebate(any(), any(), any());
    }

    @Test
    void handleParticipantJoinRequested_noMods_shouldNotNotify() {
        var event = new ParticipantJoinRequestedEvent(1, 10, 20, "John", "Doe", "johndoe",
                null, "OBSERVER", "PARTICIPANT", "REQUESTED",
                List.of(), "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, null, null, "REQUESTED");
        when(wsMapper.toNotification(event)).thenReturn(notification);
        when(participantCacheService.getCreatorAndModeratorIds(10))
                .thenReturn(List.of());

        consumer.handleParticipantJoinRequested(event);

        verify(wsMapper).toNotification(event);
        verify(participantCacheService).getCreatorAndModeratorIds(10);
        verify(wsPublisher, never()).notifyUser(any(), any(), any(), any());
        verify(wsPublisher, never()).publishToDebate(any(), any(), any());
    }

    @Test
    void handleParticipantDeclined_shouldNotPublishOrNotify() {
        var event = new ParticipantDeclinedEvent(1, 10, 20, "DECLINED",
                "John", "Doe", "johndoe", "picture-20", List.of(10), "Test Debate");

        consumer.handleParticipantDeclined(event);

        verifyNoInteractions(wsMapper, participantCacheService, wsPublisher);
    }

    @Test
    void handleParticipantLeft_shouldPublishInlineResponse() {
        var event = new ParticipantLeftEvent(5, 10, 20, "LEFT");

        consumer.handleParticipantLeft(event);

        var captor = ArgumentCaptor.forClass(ParticipantResponse.class);
        verify(wsPublisher).publishToDebate(eq(10), eq("PARTICIPANT_LEFT"), captor.capture());
        verifyNoInteractions(wsMapper);

        var response = captor.getValue();
        assertThat(response.id()).isEqualTo(5);
        assertThat(response.user().userId()).isEqualTo(20);
        assertThat(response.user().firstName()).isNull();
        assertThat(response.user().lastName()).isNull();
        assertThat(response.user().userName()).isNull();
        assertThat(response.user().profilePictureId()).isNull();
        assertThat(response.side()).isNull();
        assertThat(response.role()).isNull();
        assertThat(response.status()).isEqualTo("LEFT");
    }

    @Test
    void handleParticipantKicked_shouldPublishAndNotify() {
        var event = new ParticipantKickedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "KICKED",
                "Test Debate");
        var response = new ParticipantResponse(1,
                new ParticipantResponse.UserInfo(20, "John", "Doe", "johndoe", "picture-20"),
                null, null, null);
        var notification = new WsNotification(1, 20, null, null, null, null, null, "KICKED");
        when(wsMapper.toParticipantResponse(event)).thenReturn(response);
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantKicked(event);

        verify(wsMapper).toParticipantResponse(event);
        verify(wsMapper).toNotification(event);
        verify(wsPublisher).publishToDebate(10, "PARTICIPANT_KICKED", response);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_KICKED", 10, notification);
    }

    @Test
    void handleParticipantModeratorAssigned_shouldPublishAndNotify() {
        var event = new ParticipantModeratorAssignedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "MODERATOR",
                "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, null, "MODERATOR", null);
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantModeratorAssigned(event);

        var captor = ArgumentCaptor.forClass(ParticipantResponse.class);
        verify(wsPublisher).publishToDebate(eq(10), eq("PARTICIPANT_MODERATOR_ASSIGNED"), captor.capture());
        verify(wsMapper).toNotification(event);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_MODERATOR_ASSIGNED", 10, notification);

        var response = captor.getValue();
        assertThat(response.id()).isEqualTo(1);
        assertThat(response.user().userId()).isEqualTo(20);
        assertThat(response.user().firstName()).isEqualTo("John");
        assertThat(response.user().lastName()).isEqualTo("Doe");
        assertThat(response.user().userName()).isEqualTo("johndoe");
        assertThat(response.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(response.role()).isEqualTo("MODERATOR");
        assertThat(response.side()).isNull();
        assertThat(response.status()).isNull();
    }

    @Test
    void handleParticipantModeratorRemoved_shouldPublishAndNotify() {
        var event = new ParticipantModeratorRemovedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "PARTICIPANT",
                "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, null, "PARTICIPANT", null);
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantModeratorRemoved(event);

        var captor = ArgumentCaptor.forClass(ParticipantResponse.class);
        verify(wsPublisher).publishToDebate(eq(10), eq("PARTICIPANT_MODERATOR_REMOVED"), captor.capture());
        verify(wsMapper).toNotification(event);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_MODERATOR_REMOVED", 10, notification);

        var response = captor.getValue();
        assertThat(response.id()).isEqualTo(1);
        assertThat(response.user().userId()).isEqualTo(20);
        assertThat(response.user().firstName()).isEqualTo("John");
        assertThat(response.user().lastName()).isEqualTo("Doe");
        assertThat(response.user().userName()).isEqualTo("johndoe");
        assertThat(response.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(response.role()).isEqualTo("PARTICIPANT");
        assertThat(response.side()).isNull();
        assertThat(response.status()).isNull();
    }

    @Test
    void handleParticipantSideChanged_shouldPublishAndNotify() {
        var event = new ParticipantSideChangedEvent(1, 10, 20, "FOR", "Test Debate");
        var notification = new WsNotification(1, 20, null, null, null, "FOR", null, null);
        when(wsMapper.toNotification(event)).thenReturn(notification);

        consumer.handleParticipantSideChanged(event);

        var captor = ArgumentCaptor.forClass(ParticipantResponse.class);
        verify(wsPublisher).publishToDebate(eq(10), eq("PARTICIPANT_SIDE_CHANGED"), captor.capture());
        verify(wsMapper).toNotification(event);
        verify(wsPublisher).notifyUser(20, "PARTICIPANT_SIDE_CHANGED", 10, notification);

        var response = captor.getValue();
        assertThat(response.id()).isEqualTo(1);
        assertThat(response.user().userId()).isEqualTo(20);
        assertThat(response.user().firstName()).isNull();
        assertThat(response.user().lastName()).isNull();
        assertThat(response.user().userName()).isNull();
        assertThat(response.user().profilePictureId()).isNull();
        assertThat(response.side()).isEqualTo("FOR");
        assertThat(response.role()).isNull();
        assertThat(response.status()).isNull();
    }

    @Test
    void handleVoteOpened_shouldPublishPayload() {
        var event = new VoteOpenedEvent(10, "OPEN", null);
        var payload = new WsVotePayload(10, "OPEN", null);
        when(wsMapper.toWsVotePayload(event)).thenReturn(payload);

        consumer.handleVoteOpened(event);

        verify(wsMapper).toWsVotePayload(event);
        verify(wsPublisher).publishToDebate(10, "VOTE_OPENED", payload);
    }

    @Test
    void handleVoteOpened_withVoteEndsAt_includesInPayload() {
        var event = new VoteOpenedEvent(10, "OPEN", Instant.parse("2026-07-01T12:00:00Z"));
        var payload = new WsVotePayload(10, "OPEN", Instant.parse("2026-07-01T12:00:00Z"));
        when(wsMapper.toWsVotePayload(event)).thenReturn(payload);

        consumer.handleVoteOpened(event);

        verify(wsMapper).toWsVotePayload(event);
        verify(wsPublisher).publishToDebate(10, "VOTE_OPENED", payload);
        assertThat(payload.voteEndsAt()).isEqualTo(Instant.parse("2026-07-01T12:00:00Z"));
    }

    @Test
    void handleVoteOpened_withoutVoteEndsAt_hasNullVoteEndsAt() {
        var event = new VoteOpenedEvent(10, "OPEN", null);
        var payload = new WsVotePayload(10, "OPEN", null);
        when(wsMapper.toWsVotePayload(event)).thenReturn(payload);

        consumer.handleVoteOpened(event);

        verify(wsMapper).toWsVotePayload(event);
        verify(wsPublisher).publishToDebate(10, "VOTE_OPENED", payload);
        assertThat(payload.voteEndsAt()).isNull();
    }

    @Test
    void unknown_shouldNotPublish() {
        var event = new Object();

        consumer.unknown(event);

        verifyNoInteractions(wsPublisher);
        verifyNoInteractions(wsMapper);
    }
}
