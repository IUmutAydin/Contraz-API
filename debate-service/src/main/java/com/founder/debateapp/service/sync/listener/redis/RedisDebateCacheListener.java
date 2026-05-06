package com.founder.debateapp.service.sync.listener.redis;

import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.sync.event.*;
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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        try {
            sessionService.findByDebateId(event.debateId())
                    .ifPresent(debateCacheService::cacheLiveDebate);
            log.info("Cached LIVE debate id={}", event.debateId());
        } catch (Exception e) {
            log.error("Failed to cache LIVE debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        try {
            if (debateCacheService.isDebateCached(event.debateId())) {
                sessionService.findByDebateId(event.debateId())
                        .ifPresent(debateCacheService::cacheLiveDebate);
                log.info("Refreshed LIVE debate cache id={}", event.debateId());
            }
        } catch (Exception e) {
            log.error("Failed to refresh debate cache id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        try {
            debateCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for completed debate id={}", event.debateId());
        } catch (Exception e) {
            log.error("Failed to invalidate cache for completed debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        try {
            debateCacheService.invalidateDebate(event.debateId());
            log.info("Invalidated cache for cancelled debate id={}", event.debateId());
        } catch (Exception e) {
            log.error("Failed to invalidate cache for cancelled debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleVoteCast(VoteCastEvent event) {
        try {
            if (event.previousSide() != null) {
                debateCacheService.decrementVote(event.debateId(), event.previousSide());
            }
            debateCacheService.incrementVote(event.debateId(), event.side());
            log.debug("Updated vote cache for debate id={}: previousSide={}, newSide={}", event.debateId(), event.previousSide(), event.side());
        } catch (Exception e) {
            log.error("Failed to update vote cache for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        try {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status()
            );
            debateCacheService.addParticipantToSet(event.debateId(), event.userId());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached joined participant userId={} for debate id={}", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to cache participant for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        try {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status()
            );
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached join-requested participant userId={} for debate id={} (no Set add)", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to cache join-requested participant for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        try {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status()
            );
            debateCacheService.addParticipantToSet(event.debateId(), event.userId());
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached accepted participant userId={} for debate id={}", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to cache accepted participant for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        try {
            debateCacheService.cacheParticipant(
                    event.debateId(), event.userId(),
                    event.side(), event.role(), event.status()
            );
            cacheProfileIfMissing(event.userId(), event.firstName(), event.lastName(), event.userName());
            log.debug("Cached invited participant userId={} for debate id={}", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to cache invited participant for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        try {
            debateCacheService.removeParticipant(event.debateId(), event.userId());
            log.debug("Removed participant userId={} from debate id={} cache", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to remove participant from cache for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        try {
            debateCacheService.updateParticipantSide(event.debateId(), event.userId(), event.side());
            log.debug("Updated side for userId={} in debate id={} cache to {}", event.userId(), event.debateId(), event.side());
        } catch (Exception e) {
            log.error("Failed to update participant side in cache for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        try {
            debateCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to MODERATOR for userId={} in debate id={} cache", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to update participant role in cache for debate id={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        try {
            debateCacheService.updateParticipantRole(event.debateId(), event.userId(), event.role());
            log.debug("Updated role to PARTICIPANT for userId={} in debate id={} cache", event.userId(), event.debateId());
        } catch (Exception e) {
            log.error("Failed to update participant role in cache for debate id={}", event.debateId(), e);
        }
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