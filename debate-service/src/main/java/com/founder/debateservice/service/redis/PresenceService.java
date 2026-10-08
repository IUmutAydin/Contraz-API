package com.founder.debateservice.service.redis;

import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.presence.PresenceUserResponse;
import com.founder.debateservice.mapper.presence.PresenceMapper;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.PresenceRedisRepository;
import com.founder.debateservice.service.core.participant.ParticipantService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private final PresenceRedisRepository presenceRedisRepository;
    private final ParticipantService participantService;
    private final UserProfileCacheService userProfileCacheService;
    private final LiveDebateRedisRepository liveDebateRedisRepository;
    private final PresenceMapper presenceMapper;

    public void setOnline(Integer userId, Integer debateId, String sessionId) {
        saveOnline(userId, debateId, sessionId);
        log.debug("Presence set online for userId={}, debateId={}, sessionId={}", userId, debateId, sessionId);
    }

    public Optional<CachedPresenceDocument> setOffline(Integer userId, String sessionId) {
        return presenceRedisRepository.findById(userId)
                .filter(doc -> "ONLINE".equals(doc.getStatus()))
                .filter(doc -> sessionId != null && sessionId.equals(doc.getSessionId()))
                .map(doc -> {
                    doc.setStatus("OFFLINE");
                    doc.setLastSeen(Instant.now());
                    presenceRedisRepository.save(doc);
                    log.debug("Presence set offline for userId={}, sessionId={}", userId, sessionId);
                    return doc;
                });
    }

    private void saveOnline(Integer userId, Integer debateId, String sessionId) {
        var doc = CachedPresenceDocument.builder()
                .userId(userId)
                .status("ONLINE")
                .lastSeen(Instant.now())
                .currentDebate(debateId)
                .sessionId(sessionId)
                .build();
        presenceRedisRepository.save(doc);
    }

    public boolean isOnline(Integer userId, Integer debateId) {
        return presenceRedisRepository.findById(userId)
                .map(doc -> "ONLINE".equals(doc.getStatus())
                        && debateId.equals(doc.getCurrentDebate()))
                .orElse(false);
    }

    public Integer getCurrentDebate(Integer userId) {
        return presenceRedisRepository.findById(userId)
                .map(CachedPresenceDocument::getCurrentDebate)
                .orElse(null);
    }

    public List<Integer> getOnlineCreatorOrModeratorIds(Integer debateId) {
        var creatorModeratorIds = participantService.findCreatorAndModeratorIds(debateId);
        if (creatorModeratorIds.isEmpty()) return List.of();
        return presenceRedisRepository.findAllById(creatorModeratorIds).stream()
                .filter(doc -> "ONLINE".equals(doc.getStatus())
                        && debateId.equals(doc.getCurrentDebate()))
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
                .filter(debateId -> debateId != null)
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
