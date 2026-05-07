package com.founder.debateapp.service.sync.listener.redis;

import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisDebateCacheListener {

    private final DebateCacheService debateCacheService;
    private final UserProfileCacheService userProfileCacheService;
    private final SessionService sessionService;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        syncErrorHandler.handle("DebateStartedEvent cache for debateId=" + event.debateId(), () -> {
            sessionService.findByDebateId(event.debateId())
                    .ifPresent(debateCacheService::cacheLiveDebate);
            log.info("Cached LIVE debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        syncErrorHandler.handle("DebateUpdatedEvent cache for debateId=" + event.debateId(), () -> {
            if (debateCacheService.isDebateCached(event.debateId())) {
                sessionService.findByDebateId(event.debateId())
                        .ifPresent(debateCacheService::cacheLiveDebate);
                log.info("Refreshed LIVE debate cache id={}", event.debateId());
            }
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("DebateCompletedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for completed debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("DebateCancelledEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for cancelled debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateDeleted(DebateDeletedEvent event) {
        syncErrorHandler.handle("DebateDeletedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for deleted debate id={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleVoteCast(VoteCastEvent event) {
        syncErrorHandler.handle("VoteCastEvent cache for debateId=" + event.debateId(), () -> {
            if (event.previousSide() != null) {
                debateCacheService.decrementVote(event.debateId(), event.previousSide());
            }
            debateCacheService.incrementVote(event.debateId(), event.side());
            log.debug("Updated vote cache for debate id={}: previousSide={}, newSide={}",
                    event.debateId(), event.previousSide(), event.side());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        syncErrorHandler.handle("ParticipantJoinedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            debateCacheService.addParticipantToSet(event.debateId(), event.userId());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached joined participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        syncErrorHandler.handle("ParticipantJoinRequestedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached join-requested participant userId={} for debate id={} (no Set add)",
                    event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        syncErrorHandler.handle("ParticipantAcceptedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            debateCacheService.addParticipantToSet(event.debateId(), event.userId());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached accepted participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        syncErrorHandler.handle("ParticipantInvitedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached invited participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        syncErrorHandler.handle("ParticipantDeclinedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    null, null, event.status());
            log.debug("Cached declined participant userId={} for debate id={}", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        syncErrorHandler.handle("ParticipantLeftEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.removeParticipant(event.debateId(), event.userId());
            log.debug("Removed participant userId={} from debate id={} cache", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        syncErrorHandler.handle("ParticipantKickedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.removeParticipant(event.debateId(), event.userId());
            log.debug("Removed kicked participant userId={} from debate id={} cache", event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        syncErrorHandler.handle("ParticipantSideChangedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.updateParticipantSide(event.debateId(), event.userId(), event.side());
            log.debug("Updated side for userId={} in debate id={} cache to {}",
                    event.userId(), event.debateId(), event.side());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorAssignedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to MODERATOR for userId={} in debate id={} cache",
                    event.userId(), event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorRemovedEvent cache for debateId=" + event.debateId(), () -> {
            debateCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to PARTICIPANT for userId={} in debate id={} cache",
                    event.userId(), event.debateId());
        });
    }

    private void cacheProfileIfMissing(Integer userId, String firstName, String lastName, String userName) {
        if (!userProfileCacheService.isCached(userId)) {
            userProfileCacheService.cacheProfile(CachedUserProfile.builder()
                    .userId(userId)
                    .username(userName)
                    .firstName(firstName)
                    .lastName(lastName)
                    .build());
        }
    }
}
