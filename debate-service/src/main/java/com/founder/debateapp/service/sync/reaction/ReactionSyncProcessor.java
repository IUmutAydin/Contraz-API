package com.founder.debateapp.service.sync.reaction;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReactionSyncProcessor {

    private final ReactionCacheService reactionCacheService;
    private final ReactionService reactionService;
    private final DebateDocumentHelper helper;
    private final DebateLiveCacheService liveCacheService;

    private final ConcurrentHashMap<Integer, Lock> locks = new ConcurrentHashMap<>();

    private Lock getLock(Integer debateId) {
        return locks.computeIfAbsent(debateId, k -> new ReentrantLock());
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 10000)
    public void flushPendingReactions() {
        var liveIds = liveCacheService.getAllCachedLiveDebateIds();
        if (liveIds == null || liveIds.isEmpty()) {
            locks.keySet().retainAll(Set.of());
            return;
        }

        locks.keySet().retainAll(liveIds);

        for (Integer debateId : liveIds) {
            Lock lock = getLock(debateId);
            if (!lock.tryLock()) continue;
            try {
                doFlush(debateId);
            } catch (Exception e) {
                log.error("Failed reaction-flush for debateId={}", debateId, e);
            } finally {
                lock.unlock();
            }
        }
    }

    public void finalFlush(Integer debateId) {
        Lock lock = getLock(debateId);
        lock.lock();
        try {
            boolean complete = doFlush(debateId);
            if (!complete) {
                throw new RuntimeException("Pending reactions remain for debateId=" + debateId);
            }
            reactionCacheService.deleteReactionKeys(debateId);
            log.info("Final reaction flush completed for debateId={}", debateId);
        } finally {
            lock.unlock();
            locks.remove(debateId);
        }
    }

    private boolean doFlush(Integer debateId) {
        var items = reactionCacheService.getPendingItems(debateId);
        if (items.isEmpty()) return true;

        int processed = 0;
        boolean complete = true;
        for (var item : items) {
            try {
                applyOperation(debateId, item);
                processed++;
            } catch (Exception e) {
                log.error("Failed to flush {} for debateId={} argId={} userId={}, stopping batch",
                        item.operation(), debateId, item.argumentId(), item.userId(), e);
                complete = false;
                break;
            }
        }

        if (processed > 0) {
            reactionCacheService.clearPending(debateId, processed);
        }
        log.debug("Flushed {}/{} pending reactions for debateId={}",
                processed, items.size(), debateId);
        return complete;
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
