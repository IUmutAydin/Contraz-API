package com.founder.debateservice.service.redis;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.repository.redis.LiveDebateQueryRepository;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateLiveCacheService {

    private final LiveDebateRedisRepository liveDebateRepository;
    private final LiveDebateQueryRepository liveDebateQueryRepository;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final DebateMvpVoteCacheService mvpVoteCacheService;
    private final UserProfileCacheService userProfileCacheService;
    private final CacheMapper cacheMapper;

    public void cacheLiveDebate(LiveDebateDocument doc) {
        liveDebateRepository.save(doc);
        log.debug("Cached LIVE debate id={}", doc.getId());
    }

    public void updateLiveDebate(DebateUpdatedEvent event) {
        var existing = liveDebateRepository.findById(event.debateId()).orElse(null);
        if (existing == null) {
            cacheLiveDebate(cacheMapper.toLiveDebateDocument(event));
            return;
        }
        cacheMapper.updateLiveDebateDocument(event, existing);
        liveDebateRepository.save(existing);
        log.debug("Updated live debate cache id={}", event.debateId());
    }

    public void updateClubSnapshot(Integer clubId, String title, String bannerRef) {
        var debates = liveDebateQueryRepository.findByClubId(clubId);
        for (var debate : debates) {
            debate.setClubTitle(title);
            debate.setClubBannerRef(bannerRef);
            liveDebateRepository.save(debate);
        }
        log.debug("Updated club snapshot in live debate cache for clubId={}, debateCount={}",
                clubId, debates.size());
    }

    public boolean isDebateCached(Integer debateId) {
        return liveDebateRepository.existsById(debateId);
    }

    public List<DebateListResponse> getLiveDebatesList(DebateFormat format, DebateVisibility visibility,
                                                         List<String> tags, String search,
                                                         Set<Integer> blockedCreatorIds) {
        var cachedDebates = liveDebateQueryRepository.findByFilters(format, visibility, tags, search,
                blockedCreatorIds);
        return mapLiveDebates(cachedDebates);
    }

    private List<DebateListResponse> mapLiveDebates(List<LiveDebateDocument> cachedDebates) {
        if (cachedDebates.isEmpty()) return List.of();

        var creatorIds = cachedDebates.stream()
                .map(LiveDebateDocument::getCreatorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        var profiles = userProfileCacheService.getOrLoadBatch(creatorIds);

        return cachedDebates.stream()
                .map(doc -> {
                    int count = participantCacheService.getCachedParticipantCount(doc.getId());
                    int sideCount = participantCacheService.getCachedSideCount(doc.getId());
                    var profile = profiles.get(doc.getCreatorId());
                    var creator = DebateListResponse.CreatorInfo.builder()
                            .userId(doc.getCreatorId())
                            .firstName(profile != null ? profile.getFirstName() : null)
                            .lastName(profile != null ? profile.getLastName() : null)
                            .userName(profile != null ? profile.getUsername() : null)
                            .profilePictureId(profile != null ? profile.getProfilePictureId() : null)
                            .build();
                    return cacheMapper.toListResponse(doc, creator)
                            .withParticipantCount(count > 0 ? count : null)
                            .withSideCount(sideCount > 0 ? sideCount : null);
                })
                .toList();
    }

    public List<Integer> getAllCachedLiveDebateIds() {
        return liveDebateQueryRepository.findAllIds();
    }

    public void invalidateDebate(Integer debateId) {
        participantCacheService.invalidateParticipants(debateId);
        voteCacheService.invalidateVotes(debateId);
        mvpVoteCacheService.invalidateMvpVotes(debateId);
        liveDebateRepository.deleteById(debateId);
        log.debug("Invalidated cache for debateId={}", debateId);
    }
}
