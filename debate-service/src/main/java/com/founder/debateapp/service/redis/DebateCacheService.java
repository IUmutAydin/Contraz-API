package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateCacheService {

    private static final String LIVE_KEY_PREFIX = "debate:live:";
    private static final String LIVE_IDS_KEY = "debate:live:ids";
    private static final String PARTICIPANT_KEY_PREFIX = "debate:participant:";
    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";
    private static final String VOTES_KEY_PREFIX = "debate:votes:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final CacheMapper cacheMapper;
    private final SessionService sessionService;
    private final UserProfileCacheService userProfileCacheService;

    public void upsertLiveDebate(Integer debateId) {
        sessionService.findByDebateId(debateId)
                .ifPresent(this::cacheLiveDebate);
    }

    public void refreshLiveDebate(Integer debateId) {
        if (!isDebateCached(debateId)) {
            return;
        }
        sessionService.findByDebateId(debateId)
                .ifPresent(this::cacheLiveDebate);
    }

    public void cacheLiveDebate(DebateSessionDocument document) {
        long ttlSeconds = redisProperties.getCache().getDebateTtlSeconds();
        String liveKey = LIVE_KEY_PREFIX + document.getDebateId();

        CachedLiveDebate cached = cacheMapper.toCachedLiveDebate(document);
        redisTemplate.opsForHash().putAll(liveKey, cached.toMap());
        redisTemplate.expire(liveKey, Duration.ofSeconds(ttlSeconds));
        redisTemplate.opsForSet().add(LIVE_IDS_KEY, document.getDebateId().toString());
        log.debug("Cached LIVE debate id={}", document.getDebateId());
    }

    public boolean isDebateCached(Integer debateId) {
        return redisTemplate.hasKey(LIVE_KEY_PREFIX + debateId);
    }

    public List<CachedLiveDebate> getAllCachedLiveDebates() {
        var ids = redisTemplate.opsForSet().members(LIVE_IDS_KEY);
        if (ids == null || ids.isEmpty()) return List.of();

        var results = new ArrayList<CachedLiveDebate>();
        for (Object id : ids) {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(LIVE_KEY_PREFIX + id);
            if (!raw.isEmpty()) {
                results.add(CachedLiveDebate.fromMap(toStringMap(raw)));
            } else {
                redisTemplate.opsForSet().remove(LIVE_IDS_KEY, id);
            }
        }
        return results;
    }

    public List<Integer> getAllCachedLiveDebateIds() {
        var ids = redisTemplate.opsForSet().members(LIVE_IDS_KEY);
        if (ids == null || ids.isEmpty()) return List.of();
        return ids.stream().map(id -> Integer.parseInt(id.toString())).toList();
    }

    public void invalidateDebate(Integer debateId) {
        redisTemplate.delete(LIVE_KEY_PREFIX + debateId);
        redisTemplate.delete(VOTES_KEY_PREFIX + debateId);

        var ids = redisTemplate.opsForSet().members(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        if (ids != null) {
            for (Object id : ids) {
                redisTemplate.delete(PARTICIPANT_KEY_PREFIX + debateId + ":" + id);
            }
        }
        redisTemplate.delete(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        redisTemplate.opsForSet().remove(LIVE_IDS_KEY, debateId.toString());
        log.debug("Invalidated cache for debateId={}", debateId);
    }

    public void cacheParticipant(Integer debateId, Integer userId, String side, String role, String status) {
        long ttlSeconds = redisProperties.getCache().getDebateTtlSeconds();
        String key = PARTICIPANT_KEY_PREFIX + debateId + ":" + userId;

        redisTemplate.opsForHash().putAll(key, CachedParticipant.builder()
                .side(side).role(role).status(status).build().toMap());
        redisTemplate.expire(key, Duration.ofSeconds(ttlSeconds));
        log.debug("Cached participant userId={} for debateId={} with status={}", userId, debateId, status);
    }

    public void addParticipantToSet(Integer debateId, Integer userId) {
        long ttlSeconds = redisProperties.getCache().getDebateTtlSeconds();
        redisTemplate.opsForSet().add(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString());
        redisTemplate.expire(PARTICIPANT_IDS_KEY_PREFIX + debateId, Duration.ofSeconds(ttlSeconds));
        log.debug("Added userId={} to participant set for debateId={}", userId, debateId);
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        redisTemplate.delete(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId);
        redisTemplate.opsForSet().remove(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString());
        log.debug("Removed participant userId={} from debateId={} cache", userId, debateId);
    }

    public void updateParticipantSide(Integer debateId, Integer userId, String side) {
        redisTemplate.opsForHash().put(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId, "side", side);
        log.debug("Updated side for userId={} in debateId={} cache to {}", userId, debateId, side);
    }

    public void updateParticipantRole(Integer debateId, Integer userId, String role) {
        redisTemplate.opsForHash().put(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId, "role", role);
        log.debug("Updated role for userId={} in debateId={} cache to {}", userId, debateId, role);
    }

    public void incrementVote(Integer debateId, String side) {
        String key = VOTES_KEY_PREFIX + debateId;
        redisTemplate.opsForHash().increment(key, side, 1);
        redisTemplate.expire(key, Duration.ofSeconds(redisProperties.getCache().getDebateTtlSeconds()));
        log.debug("Incremented vote for debateId={}, side={}", debateId, side);
    }

    public void decrementVote(Integer debateId, String side) {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + debateId, side, -1);
        log.debug("Decremented vote for debateId={}, side={}", debateId, side);
    }

    public VoteCountResponse getCachedVoteCounts(Integer debateId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + debateId);
        if (raw.isEmpty()) return null;
        long forVotes = toLong(raw.get("FOR"));
        long againstVotes = toLong(raw.get("AGAINST"));
        return new VoteCountResponse(forVotes, againstVotes, forVotes + againstVotes);
    }

    public boolean isParticipantsCached(Integer debateId) {
        return redisTemplate.hasKey(PARTICIPANT_IDS_KEY_PREFIX + debateId);
    }

    public int getCachedParticipantCount(Integer debateId) {
        var count = redisTemplate.opsForSet().size(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        return count != null ? count.intValue() : 0;
    }

    public List<Integer> getCachedParticipantIds(Integer debateId) {
        var ids = redisTemplate.opsForSet().members(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        if (ids == null || ids.isEmpty()) return List.of();
        return ids.stream().map(id -> Integer.parseInt(id.toString())).toList();
    }

    public CachedParticipant getCachedParticipant(Integer debateId, Integer userId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId);
        if (raw.isEmpty()) return null;
        return CachedParticipant.fromMap(toStringMap(raw));
    }

    public Page<ParticipantResponse> getLiveParticipants(Integer debateId, String status, Pageable pageable) {
        var userIds = getCachedParticipantIds(debateId);
        if (userIds.isEmpty()) return Page.empty(pageable);

        var profiles = userProfileCacheService.getOrLoadBatch(new LinkedHashSet<>(userIds));

        var participants = new ArrayList<ParticipantResponse>();
        for (Integer uid : userIds) {
            var cached = getCachedParticipant(debateId, uid);
            if (cached == null) continue;
            if (status != null && !status.equals(cached.status())) continue;

            var profile = profiles.get(uid);
            participants.add(new ParticipantResponse(
                    null,
                    new ParticipantResponse.UserInfo(
                            uid,
                            profile != null ? profile.firstName() : null,
                            profile != null ? profile.lastName() : null,
                            profile != null ? profile.username() : null,
                            profile != null ? profile.profilePictureId() : null),
                    cached.side(),
                    cached.role(),
                    cached.status()));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), participants.size());
        if (start >= participants.size()) return Page.empty(pageable);

        return new PageImpl<>(participants.subList(start, end), pageable, participants.size());
    }

    public void warmUp(List<DebateSessionDocument> liveDebates) {
        log.info("Warming up debate cache...");
        liveDebates.forEach(this::cacheLiveDebate);
        log.info("Debate cache warm-up completed, cached {} debates", liveDebates.size());
    }

    private Map<String, String> toStringMap(Map<Object, Object> raw) {
        Map<String, String> result = new HashMap<>();
        raw.forEach((k, v) -> result.put(k.toString(), v != null ? v.toString() : ""));
        return result;
    }

    private long toLong(Object val) {
        if (val == null) return 0;
        String s = val.toString();
        if (s.isBlank()) return 0;
        return Long.parseLong(s);
    }
}
