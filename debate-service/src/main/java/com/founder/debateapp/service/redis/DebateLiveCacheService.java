package com.founder.debateapp.service.redis;

import com.founder.debateapp.document.redis.LiveDebateDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.repository.redis.LiveDebateQueryRepository;
import com.founder.debateapp.repository.redis.LiveDebateRedisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateLiveCacheService {

    private final LiveDebateRedisRepository liveDebateRepository;
    private final LiveDebateQueryRepository liveDebateQueryRepository;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final CacheMapper cacheMapper;

    public void cacheLiveDebate(LiveDebateDocument doc) {
        liveDebateRepository.save(doc);
        log.debug("Cached LIVE debate id={}", doc.getId());
    }

    public boolean isDebateCached(Integer debateId) {
        return liveDebateRepository.existsById(debateId);
    }

    public List<DebateListResponse> getLiveDebatesList(DebateFormat format, DebateVisibility visibility,
                                                         List<String> tags, String search) {
        var cachedDebates = liveDebateQueryRepository.findByFilters(format, visibility, tags, search);
        if (cachedDebates.isEmpty()) return List.of();

        return cachedDebates.stream()
                .map(doc -> {
                    int count = participantCacheService.getCachedParticipantCount(doc.getId());
                    return cacheMapper.toListResponse(doc).withParticipantCount(count > 0 ? count : null);
                })
                .toList();
    }

    public List<Integer> getAllCachedLiveDebateIds() {
        return liveDebateQueryRepository.findAllIds();
    }

    public LiveDebateDocument findCachedDebate(Integer debateId) {
        return liveDebateRepository.findById(debateId).orElse(null);
    }

    public void invalidateDebate(Integer debateId) {
        participantCacheService.invalidateParticipants(debateId);
        voteCacheService.invalidateVotes(debateId);
        liveDebateRepository.deleteById(debateId);
        log.debug("Invalidated cache for debateId={}", debateId);
    }
}
