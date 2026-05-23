package com.founder.debateapp.service.redis;

import com.founder.debateapp.document.redis.CachedPresenceDocument;
import com.founder.debateapp.repository.redis.PresenceRedisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private final PresenceRedisRepository presenceRedisRepository;
    private final DebateParticipantCacheService participantCacheService;

    public void heartbeat(Integer userId, Integer debateId) {
        var doc = CachedPresenceDocument.builder()
                .userId(userId)
                .status("ONLINE")
                .lastSeen(Instant.now())
                .currentDebate(debateId)
                .build();
        presenceRedisRepository.save(doc);
        log.debug("Presence heartbeat for userId={}, debateId={}", userId, debateId);
    }

    public void setOnline(Integer userId, Integer debateId) {
        var doc = CachedPresenceDocument.builder()
                .userId(userId)
                .status("ONLINE")
                .lastSeen(Instant.now())
                .currentDebate(debateId)
                .build();
        presenceRedisRepository.save(doc);
        log.debug("Presence set online for userId={}, debateId={}", userId, debateId);
    }

    public void setOffline(Integer userId) {
        presenceRedisRepository.findById(userId).ifPresent(doc -> {
            doc.setStatus("OFFLINE");
            doc.setLastSeen(Instant.now());
            presenceRedisRepository.save(doc);
        });
        log.debug("Presence set offline for userId={}", userId);
    }

    public boolean isOnline(Integer userId) {
        return presenceRedisRepository.findById(userId)
                .map(doc -> "ONLINE".equals(doc.getStatus()))
                .orElse(false);
    }

    public Integer getCurrentDebate(Integer userId) {
        return presenceRedisRepository.findById(userId)
                .map(CachedPresenceDocument::getCurrentDebate)
                .orElse(null);
    }

    public List<Integer> getOnlineCreatorOrModeratorIds(Integer debateId) {
        var creatorModeratorIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        if (creatorModeratorIds.isEmpty()) return List.of();
        return creatorModeratorIds.stream()
                .filter(uid -> {
                    var opt = presenceRedisRepository.findById(uid);
                    return opt.isPresent() && "ONLINE".equals(opt.get().getStatus());
                })
                .toList();
    }

    public void clearAllPresence() {
        presenceRedisRepository.deleteAll();
        log.info("Cleared all presence data");
    }

    public List<Integer> getOnlineUserIds() {
        return presenceRedisRepository.findAll().stream()
                .map(CachedPresenceDocument::getUserId)
                .toList();
    }
}
