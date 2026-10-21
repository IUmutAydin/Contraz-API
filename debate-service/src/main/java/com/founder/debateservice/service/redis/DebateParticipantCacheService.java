package com.founder.debateservice.service.redis;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.repository.redis.LiveParticipantQueryRepository;
import com.founder.debateservice.repository.redis.LiveParticipantRedisRepository;
import com.founder.debateservice.util.PageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateParticipantCacheService {

    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";

    private final LiveParticipantRedisRepository participantRepository;
    private final LiveParticipantQueryRepository participantQueryRepository;
    private final UserProfileCacheService userProfileCacheService;
    private final CacheMapper cacheMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    public void cacheParticipant(Integer debateId, Integer userId, String side, String role, String status) {
        var cacheId = debateId + ":" + userId;
        var cached = participantRepository.findById(cacheId);
        if (cached.isEmpty() && (side == null || role == null || status == null)) {
            log.warn("Skipped incomplete participant cache entry for debateId={}, userId={}", debateId, userId);
            return;
        }
        var doc = cached.orElseGet(() -> cacheMapper.toLiveParticipantDocument(debateId, userId, side, role, status));
        if (side != null) doc.setSide(side);
        if (role != null) doc.setRole(role);
        if (status != null) doc.setStatus(status);
        if (doc.getSide() == null || doc.getRole() == null || doc.getStatus() == null) {
            participantRepository.deleteById(cacheId);
            log.warn("Removed incomplete participant cache entry for debateId={}, userId={}", debateId, userId);
            return;
        }
        participantRepository.save(doc);
        log.debug("Cached participant userId={} for debateId={}", userId, debateId);
    }

    public void addParticipantToSet(Integer debateId, Integer userId) {
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString(), System.currentTimeMillis());
        redisTemplate.expire(PARTICIPANT_IDS_KEY_PREFIX + debateId, Duration.ofSeconds(43200));
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        participantRepository.deleteById(debateId + ":" + userId);
        redisTemplate.opsForZSet().remove(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString());
    }

    public LiveParticipantDocument findCachedParticipant(Integer debateId, Integer userId) {
        return participantRepository.findById(debateId + ":" + userId).orElse(null);
    }

    public boolean isParticipantsCached(Integer debateId) {
        return redisTemplate.hasKey(PARTICIPANT_IDS_KEY_PREFIX + debateId);
    }

    public int getCachedParticipantCount(Integer debateId) {
        var count = redisTemplate.opsForZSet().zCard(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        return count != null ? count.intValue() : 0;
    }

    public int getCachedSideCount(Integer debateId) {
        var participants = participantQueryRepository.findByFilters(
                debateId, ParticipantStatus.ACCEPTED, null, null);
        return (int) participants.stream()
                .filter(p -> "FOR".equals(p.getSide()) || "AGAINST".equals(p.getSide()))
                .count();
    }

    public Page<ParticipantResponse> getLiveParticipants(Integer debateId, ParticipantStatus status,
                                                           List<ParticipantRole> roles, ParticipantSide side,
                                                           Pageable pageable) {
        var filtered = participantQueryRepository.findByFilters(debateId, status, roles, side);
        if (filtered.isEmpty()) return Page.empty(pageable);

        var page = PageUtils.slice(filtered, pageable);
        var sliceIds = page.getContent().stream()
                .map(LiveParticipantDocument::getUserId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        var profiles = userProfileCacheService.getOrLoadBatch(sliceIds);

        var content = page.getContent().stream()
                .map(p -> buildParticipantResponse(p.getUserId(), p, profiles.get(p.getUserId())))
                .toList();
        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    public List<Integer> getCreatorAndModeratorIds(Integer debateId) {
        return participantQueryRepository.findByFilters(debateId, null, null, null).stream()
                .filter(p -> "CREATOR".equals(p.getRole()) || "MODERATOR".equals(p.getRole()))
                .map(LiveParticipantDocument::getUserId)
                .toList();
    }

    public List<Integer> getParticipantIdsBySide(Integer debateId, ParticipantSide side) {
        return participantQueryRepository.findByFilters(debateId, ParticipantStatus.ACCEPTED, null, side).stream()
                .map(LiveParticipantDocument::getUserId)
                .toList();
    }

    public List<Integer> getAllParticipantIds(Integer debateId) {
        var ids = redisTemplate.opsForZSet().range(PARTICIPANT_IDS_KEY_PREFIX + debateId, 0, -1);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return ids.stream()
                .map(o -> Integer.parseInt(o.toString()))
                .toList();
    }

    public void invalidateParticipants(Integer debateId) {
        var userIds = redisTemplate.opsForZSet()
                .range(PARTICIPANT_IDS_KEY_PREFIX + debateId, 0, -1);
        if (userIds != null) {
            userIds.forEach(uid -> participantRepository.deleteById(debateId + ":" + uid));
        }
        redisTemplate.delete(PARTICIPANT_IDS_KEY_PREFIX + debateId);
    }

    private ParticipantResponse buildParticipantResponse(Integer userId, LiveParticipantDocument cached, CachedUserProfileDocument profile) {
        var userInfo = ParticipantResponse.UserInfo.builder()
                .userId(userId)
                .firstName(profile != null ? profile.getFirstName() : null)
                .lastName(profile != null ? profile.getLastName() : null)
                .userName(profile != null ? profile.getUsername() : null)
                .profilePictureId(profile != null ? profile.getProfilePictureId() : null)
                .build();
        return ParticipantResponse.builder()
                .user(userInfo)
                .side(cached.getSide())
                .role(cached.getRole())
                .status(cached.getStatus())
                .build();
    }
}
