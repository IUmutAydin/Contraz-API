package com.founder.debateapp.kafka.consumer;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.event.*;
import com.founder.debateapp.mapper.WsMapper;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-ws-sync", concurrency = "3")
public class DebateWebSocketConsumer {

    private final WsPublisher wsPublisher;
    private final WsMapper wsMapper;
    private final DebateParticipantCacheService participantCacheService;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_STARTED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_COMPLETED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_DEPLETED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_CANCELLED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_UPDATED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleDebateDeleted(DebateDeletedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "DEBATE_DELETED", wsMapper.toSessionPayload(event));
    }

    @KafkaHandler
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_JOINED", wsMapper.toParticipantResponse(event, null));
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_ACCEPTED", wsMapper.toParticipantResponse(event, null));

        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_ACCEPTED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_INVITED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        var notification = wsMapper.toNotification(event);
        for (var userId : participantCacheService.getCreatorAndModeratorIds(event.debateId())) {
            wsPublisher.notifyUser(userId,
                    "PARTICIPANT_JOIN_REQUESTED", event.debateId(), notification);
        }
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        var notification = wsMapper.toNotification(event);
        for (var userId : participantCacheService.getCreatorAndModeratorIds(event.debateId())) {
            wsPublisher.notifyUser(userId,
                    "PARTICIPANT_DECLINED", event.debateId(), notification);
        }
    }

    @KafkaHandler
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_LEFT", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), null, null, null, null),
                        null, null, event.status()));
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_KICKED", wsMapper.toParticipantResponse(event, null));

        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_KICKED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_MODERATOR_ASSIGNED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                                event.lastName(), event.userName(), null),
                        null, event.role(), null));

        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_MODERATOR_ASSIGNED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_MODERATOR_REMOVED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                                event.lastName(), event.userName(), null),
                        null, event.role(), null));

        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_MODERATOR_REMOVED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "PARTICIPANT_SIDE_CHANGED", new ParticipantResponse(
                        event.participantId(),
                        new ParticipantResponse.UserInfo(event.userId(), null, null, null, null),
                        event.side(), null, null));

        wsPublisher.notifyUser(event.userId(),
                "PARTICIPANT_SIDE_CHANGED", event.debateId(), wsMapper.toNotification(event));
    }

    @KafkaHandler
    public void handleVoteOpened(VoteOpenedEvent event) {
        wsPublisher.publishToDebate(event.debateId(),
                "VOTE_OPENED", Map.of(
                        "debateId", event.debateId(),
                        "voteStatus", event.voteStatus()));
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("DebateWebSocketConsumer: ignored event: {}", event.getClass().getSimpleName());
    }
}
