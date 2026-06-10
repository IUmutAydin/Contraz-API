package com.founder.debateapp.service.redis;

import com.founder.debateapp.document.redis.CachedPresenceDocument;
import com.founder.debateapp.document.redis.LiveDebateDocument;
import com.founder.debateapp.dto.response.presence.PresenceUserResponse;
import com.founder.debateapp.mapper.PresenceMapper;
import com.founder.debateapp.repository.redis.LiveDebateRedisRepository;
import com.founder.debateapp.repository.redis.PresenceRedisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private final PresenceRedisRepository presenceRedisRepository;
    private final DebateParticipantCacheService participantCacheService;
    private final UserProfileCacheService userProfileCacheService;
    private final LiveDebateRedisRepository liveDebateRedisRepository;
    private final PresenceMapper presenceMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    public void heartbeat(Integer userId, Integer debateId) {
        var doc = CachedPresenceDocument.builder()
                .userId(userId)
                .status("ONLINE")
                .lastSeen(Instant.now())
                .currentDebate(debateId)
                .build();
        presenceRedisRepository.save(doc);
        redisTemplate.expire("presence:user:" + userId, Duration.ofSeconds(60));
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
        return presenceRedisRepository.findAllById(creatorModeratorIds).stream()
                .filter(doc -> "ONLINE".equals(doc.getStatus()))
                .map(CachedPresenceDocument::getUserId)
                .toList();
    }

    public void clearAllPresence() {
        presenceRedisRepository.deleteAll();
        log.info("Cleared all presence data");
    }

    public List<PresenceUserResponse> getOnlineUsers() {
        var onlineDocs = presenceRedisRepository.findByStatus("ONLINE");
        if (onlineDocs.isEmpty()) return List.of();

        var userIds = onlineDocs.stream()
                .map(CachedPresenceDocument::getUserId)
                .collect(Collectors.toSet());

        var debateIds = onlineDocs.stream()
                .map(CachedPresenceDocument::getCurrentDebate)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        var profiles = userProfileCacheService.getOrLoadBatch(userIds);
        var debateTitles = loadDebateTitles(debateIds);

        return onlineDocs.stream()
                .map(doc -> presenceMapper.toResponse(doc, profiles.get(doc.getUserId()), debateTitles))
                .toList();
    }

    private Map<Integer, String> loadDebateTitles(Set<Integer> debateIds) {
        if (debateIds.isEmpty()) return Map.of();
        return liveDebateRedisRepository.findAllById(debateIds).stream()
                .collect(Collectors.toMap(LiveDebateDocument::getId, LiveDebateDocument::getTitle, (a, b) -> a));
    }
}
