package com.founder.debateapp.kafka.consumer.debate;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.event.debate.DebateCancelledEvent;
import com.founder.debateapp.event.debate.DebateCompletedEvent;
import com.founder.debateapp.event.debate.DebateDeletedEvent;
import com.founder.debateapp.event.debate.DebateDepletedEvent;
import com.founder.debateapp.event.debate.DebateStartedEvent;
import com.founder.debateapp.event.debate.DebateUpdatedEvent;
import com.founder.debateapp.event.participant.ParticipantAcceptedEvent;
import com.founder.debateapp.event.participant.ParticipantDeclinedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateapp.event.participant.ParticipantKickedEvent;
import com.founder.debateapp.event.participant.ParticipantLeftEvent;
import com.founder.debateapp.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateapp.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateapp.event.participant.ParticipantSideChangedEvent;
import com.founder.debateapp.event.participant.ParticipantUnkickedEvent;
import com.founder.debateapp.event.vote.VoteOpenedEvent;
import com.founder.debateapp.mapper.websocket.WsMapper;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import com.founder.debateapp.websocket.session.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-websocket-sync", concurrency = "3")
public class DebateWebSocketConsumer {

    private final WsPublisher wsPublisher;
    private final WsMapper wsMapper;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        var payload = wsMapper.toSessionPayload(event);
        wsPublisher.publishToDebate(event.debateId(), "DEBATE_STARTED", payload);
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        var payload = wsMapper.toSessionPayload(event);
        wsPublisher.publishToDebate(event.debateId(), "DEBATE_COMPLETED", payload);
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        var payload = wsMapper.toSessionPayload(event);
        wsPublisher.publishToDebate(event.debateId(), "DEBATE_DEPLETED", payload);
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        var payload = wsMapper.toSessionPayload(event);
        wsPublisher.publishToDebate(event.debateId(), "DEBATE_CANCELLED", payload);
    }

    @KafkaHandler
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_UPDATED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateDeleted(DebateDeletedEvent event) {
        if (!webSocketSessionRegistry.hasDebate(event.debateId())) {
            return;
        }
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_DELETED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_JOINED", wsMapper.toParticipantResponse(event));
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_JOIN_REQUESTED", wsMapper.toParticipantResponse(event));
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_ACCEPTED", wsMapper.toParticipantResponse(event));
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        log.debug("Participant decline does not require WebSocket delivery: debateId={}, userId={}",
                event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_LEFT", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), null, null, null, null),
                        ParticipantSide.OBSERVER.name(), null, event.status()));
        webSocketSessionRegistry.close(event.userId(), event.debateId(), CloseStatus.NORMAL);
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_KICKED", wsMapper.toParticipantResponse(event));
        webSocketSessionRegistry.close(event.userId(), event.debateId(), CloseStatus.POLICY_VIOLATION);
    }

    @KafkaHandler
    public void handleParticipantUnkicked(ParticipantUnkickedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_UNKICKED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), null, null, null, null),
                        ParticipantSide.OBSERVER.name(), ParticipantRole.PARTICIPANT.name(), event.status()));
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_MODERATOR_ASSIGNED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                                event.lastName(), event.userName(), event.profilePictureId()),
                        null, event.role(), null));
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_MODERATOR_REMOVED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                                event.lastName(), event.userName(), event.profilePictureId()),
                        null, event.role(), null));
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_SIDE_CHANGED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), null, null, null, null),
                        event.side(), null, null));
    }

    @KafkaHandler
    public void handleVoteOpened(VoteOpenedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "VOTE_OPENED", wsMapper.toWsVotePayload(event));
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("DebateWebSocketConsumer: ignored event: {}", event.getClass().getSimpleName());
    }
}
