package com.founder.debateapp.service.sync.reaction;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.event.sync.DebateCancelledEvent;
import com.founder.debateapp.event.sync.DebateCompletedEvent;
import com.founder.debateapp.service.sync.SyncErrorHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReactionSyncProcessor {

    private static final Duration MAX_PENDING_AGE = Duration.ofMinutes(5);

    private final ReactionCacheService reactionCacheService;
    private final ReactionService reactionService;
    private final DebateDocumentHelper helper;
    private final DebateCacheService debateCacheService;
    private final SyncErrorHandler syncErrorHandler;

    private final Set<Integer> flushing = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelay = 5000, initialDelay = 10000)
    public void flushPendingReactions() {
        var liveIds = debateCacheService.getAllCachedLiveDebateIds();
        if (liveIds == null || liveIds.isEmpty()) return;

        for (Integer debateId : liveIds) {
            if (flushing.contains(debateId)) continue;
            syncErrorHandler.handle("reaction-flush for debateId=" + debateId, () -> flushForDebate(debateId));
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("reaction-final-flush for debateId=" + event.debateId(), () -> {
            flushForDebate(event.debateId());
            reactionCacheService.deleteReactionKeys(event.debateId());
            log.info("Final reaction flush completed for completed debateId={}", event.debateId());
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("reaction-final-flush for debateId=" + event.debateId(), () -> {
            flushForDebate(event.debateId());
            reactionCacheService.deleteReactionKeys(event.debateId());
            log.info("Final reaction flush completed for cancelled debateId={}", event.debateId());
        });
    }

    private void flushForDebate(Integer debateId) {
        if (!flushing.add(debateId)) return;

        try {
            var items = reactionCacheService.getPendingItems(debateId);
            if (items.isEmpty()) return;

            int processed = 0;
            for (var item : items) {
                if (isExpired(item)) {
                    log.warn("Evicting expired pending reaction: op={} argId={} userId={}",
                            item.operation(), item.argumentId(), item.userId());
                    processed++;
                    continue;
                }
                try {
                    applyOperation(debateId, item);
                    processed++;
                } catch (Exception e) {
                    log.error("Failed to flush {} for debateId={} argId={} userId={}, stopping batch",
                            item.operation(), debateId, item.argumentId(), item.userId(), e);
                    break;
                }
            }

            if (processed > 0) {
                reactionCacheService.clearPending(debateId, processed);
            }
            log.debug("Flushed {}/{} pending reactions for debateId={}",
                    processed, items.size(), debateId);
        } finally {
            flushing.remove(debateId);
        }
    }

    private boolean isExpired(PendingReaction item) {
        return item.createdAt() != null
                && Duration.between(item.createdAt(), Instant.now()).compareTo(MAX_PENDING_AGE) > 0;
    }

    private void applyOperation(Integer debateId, PendingReaction pending) {
        switch (pending.operation()) {
            case "ADD" -> applyAdd(debateId, pending);
            case "UPDATE" -> applyUpdate(debateId, pending);
            case "DELETE" -> applyDelete(debateId, pending);
            default -> log.warn("Unknown pending reaction operation: {}", pending.operation());
        }
    }

    private void applyAdd(Integer debateId, PendingReaction pending) {
        var userEmbed = helper.resolveUserEmbed(pending.userId());
        var doc = DebateReactionDocument.builder()
                .argumentId(pending.argumentId())
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(userEmbed)
                .type(pending.type())
                .createdAt(pending.createdAt())
                .build();
        try {
            reactionService.save(doc);
        } catch (DuplicateKeyException e) {
            log.debug("Reaction already exists debateId={} argId={} userId={}, idempotent",
                    debateId, pending.argumentId(), pending.userId());
        }
    }

    private void applyUpdate(Integer debateId, PendingReaction pending) {
        reactionService.updateType(debateId, pending.argumentId(), pending.userId(), pending.type());
    }

    private void applyDelete(Integer debateId, PendingReaction pending) {
        reactionService.delete(debateId, pending.argumentId(), pending.userId());
    }
}
