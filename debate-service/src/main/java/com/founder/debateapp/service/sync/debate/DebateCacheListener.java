package com.founder.debateapp.service.sync.debate;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import com.founder.debateapp.event.*;
import com.founder.debateapp.service.sync.SyncErrorHandler;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
@Slf4j
public class DebateCacheListener {

    private final DebateLiveCacheService liveCacheService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final OutboxHelper outboxHelper;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        syncErrorHandler.handle("DebateStartedEvent cache for debateId=" + event.debateId(), () -> {
            liveCacheService.upsertLiveDebate(event.debateId());
            log.info("Cached LIVE debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        syncErrorHandler.handle("DebateUpdatedEvent cache for debateId=" + event.debateId(), () -> {
            liveCacheService.refreshLiveDebate(event.debateId());
            log.info("Refreshed LIVE debate cache id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("DebateCompletedEvent cache for debateId=" + event.debateId(), () -> {
            liveCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for completed debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("DebateCancelledEvent cache for debateId=" + event.debateId(), () -> {
            liveCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for cancelled debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateDeleted(DebateDeletedEvent event) {
        syncErrorHandler.handle("DebateDeletedEvent cache for debateId=" + event.debateId(), () -> {
            liveCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for deleted debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleVoteCast(VoteCastEvent event) {
        syncErrorHandler.handle("VoteCastEvent cache for debateId=" + event.debateId(), () -> {
            if (event.previousSide() != null) {
                voteCacheService.decrementVote(event.debateId(), event.previousSide());
            }
            voteCacheService.incrementVote(event.debateId(), event.side());
            outboxHelper.markProcessed(String.valueOf(event.voteId()), AggregateType.VOTE);
            log.debug("Updated vote cache for debate id={}: previousSide={}, newSide={}",
                    event.debateId(), event.previousSide(), event.side());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        syncErrorHandler.handle("ParticipantJoinedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            participantCacheService.addParticipantToSet(event.debateId(), event.userId());
            log.debug("Cached joined participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        syncErrorHandler.handle("ParticipantJoinRequestedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            log.debug("Cached join-requested participant userId={} for debate id={} (no Set add)",
                    event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        syncErrorHandler.handle("ParticipantAcceptedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            participantCacheService.addParticipantToSet(event.debateId(), event.userId());
            log.debug("Cached accepted participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        syncErrorHandler.handle("ParticipantInvitedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            log.debug("Cached invited participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        syncErrorHandler.handle("ParticipantDeclinedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    null, null, event.status());
            log.debug("Cached declined participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        syncErrorHandler.handle("ParticipantLeftEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.removeParticipant(event.debateId(), event.userId());
            log.debug("Removed participant userId={} from debate id={} cache", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        syncErrorHandler.handle("ParticipantKickedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.removeParticipant(event.debateId(), event.userId());
            log.debug("Removed kicked participant userId={} from debate id={} cache", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        syncErrorHandler.handle("ParticipantSideChangedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.updateParticipantSide(event.debateId(), event.userId(), event.side());
            log.debug("Updated side for userId={} in debate id={} cache to {}",
                    event.userId(), event.debateId(), event.side());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorAssignedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to MODERATOR for userId={} in debate id={} cache",
                    event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorRemovedEvent cache for debateId=" + event.debateId(), () -> {
            participantCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to PARTICIPANT for userId={} in debate id={} cache",
                    event.userId(), event.debateId());
        });
    }
}
