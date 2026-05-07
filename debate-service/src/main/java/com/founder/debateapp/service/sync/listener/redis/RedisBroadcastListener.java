package com.founder.debateapp.service.sync.listener.redis;

import com.founder.debateapp.service.redis.RedisPublisher;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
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
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        syncErrorHandler.handle("DebateStartedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "DEBATE_STARTED",
                    Map.of("debateId", event.debateId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("DebateCompletedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "DEBATE_COMPLETED",
                    Map.of("debateId", event.debateId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("DebateCancelledEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "DEBATE_CANCELLED",
                    Map.of("debateId", event.debateId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateDeleted(DebateDeletedEvent event) {
        syncErrorHandler.handle("DebateDeletedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "DEBATE_DELETED",
                    Map.of("debateId", event.debateId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleVoteCast(VoteCastEvent event) {
        syncErrorHandler.handle("VoteCastEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "VOTE_CAST",
                    Map.of("debateId", event.debateId(), "voterId", event.voterId(), "side", event.side()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        syncErrorHandler.handle("ParticipantJoinedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_JOINED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        syncErrorHandler.handle("ParticipantAcceptedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_ACCEPTED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        syncErrorHandler.handle("ParticipantLeftEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_LEFT",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        syncErrorHandler.handle("ParticipantKickedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_KICKED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        syncErrorHandler.handle("ParticipantInvitedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToUser(event.userId(), "PARTICIPANT_INVITED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        syncErrorHandler.handle("ParticipantSideChangedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_SIDE_CHANGED",
                    Map.of("debateId", event.debateId(), "userId", event.userId(), "side", event.side()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorAssignedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_MODERATOR_ASSIGNED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorRemovedEvent broadcast for debateId=" + event.debateId(), () -> {
            redisPublisher.publishToDebate(event.debateId(), "PARTICIPANT_MODERATOR_REMOVED",
                    Map.of("debateId", event.debateId(), "userId", event.userId()));
        });
    }
}
