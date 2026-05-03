package com.founder.debateapp.service.sync.listener.redis;

import com.founder.debateapp.service.redis.RedisPublisher;
import com.founder.debateapp.service.sync.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisBroadcastListener {

    private final RedisPublisher redisPublisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "DEBATE_STARTED", Map.of("debateId", event.debateId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "DEBATE_COMPLETED", Map.of("debateId", event.debateId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "DEBATE_CANCELLED", Map.of("debateId", event.debateId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleVoteCast(VoteCastEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "VOTE_CAST", Map.of("debateId", event.debateId(), "voterId", event.voterId(), "side", event.side()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_JOINED", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_ACCEPTED", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_LEFT", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        redisPublisher.publishToUser(event.userId(), "PARTICIPANT_INVITED", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_SIDE_CHANGED", Map.of("debateId", event.debateId(), "userId", event.userId(), "side", event.side()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_MODERATOR_ASSIGNED", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_MODERATOR_REMOVED", Map.of("debateId", event.debateId(), "userId", event.userId()));
    }
}
