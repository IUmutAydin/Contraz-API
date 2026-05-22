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

    public List<Integer> getOnlineUserIds() {
        return presenceRedisRepository.findAll().stream()
                .map(CachedPresenceDocument::getUserId)
                .toList();
    }
}
