package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import com.founder.debateapp.util.PageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateParticipantCacheService {

    private static final String PARTICIPANT_KEY_PREFIX = "debate:participant:";
    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";
    private static final String ROLE_INDEX_PREFIX = "debate:participants:role:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final UserProfileCacheService userProfileCacheService;

    public void cacheParticipant(Integer debateId, Integer userId, String side, String role, String status) {
        long ttlSeconds = redisProperties.getCache().getDebateTtlSeconds();
        Duration ttl = Duration.ofSeconds(ttlSeconds);
        String key = PARTICIPANT_KEY_PREFIX + debateId + ":" + userId;
        redisTemplate.opsForHash().putAll(key, CachedParticipant.builder()
                .side(side).role(role).status(status).build().toMap());
        redisTemplate.expire(key, ttl);
        if (role != null) {
            addToRoleIndex(debateId, userId, role, ttl);
        }
        log.debug("Cached participant userId={} for debateId={} with status={}", userId, debateId, status);
    }

    public void addParticipantToSet(Integer debateId, Integer userId) {
        long ttlSeconds = redisProperties.getCache().getDebateTtlSeconds();
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString(), System.currentTimeMillis());
        redisTemplate.expire(PARTICIPANT_IDS_KEY_PREFIX + debateId, Duration.ofSeconds(ttlSeconds));
        log.debug("Added userId={} to participant zset for debateId={}", userId, debateId);
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        redisTemplate.delete(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId);
        redisTemplate.opsForZSet().remove(PARTICIPANT_IDS_KEY_PREFIX + debateId, userId.toString());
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

    public boolean isParticipantsCached(Integer debateId) {
        return redisTemplate.hasKey(PARTICIPANT_IDS_KEY_PREFIX + debateId);
    }

    public int getCachedParticipantCount(Integer debateId) {
        Long count = redisTemplate.opsForZSet().zCard(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        return count != null ? count.intValue() : 0;
    }

    public Map<Integer, Integer> batchGetParticipantCounts(List<Integer> debateIds) {
        if (debateIds == null || debateIds.isEmpty()) return Map.of();

        List<Object> rawResults = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (Integer id : debateIds) {
                    operations.opsForZSet().zCard(PARTICIPANT_IDS_KEY_PREFIX + id);
                }
                return null;
            }
        });

        var result = new LinkedHashMap<Integer, Integer>();
        for (int i = 0; i < debateIds.size(); i++) {
            Object val = rawResults.get(i);
            int count = val != null ? ((Number) val).intValue() : 0;
            result.put(debateIds.get(i), count > 0 ? count : null);
        }
        return result;
    }

    public List<Integer> getCachedParticipantIds(Integer debateId) {
        Set<Object> ids = redisTemplate.opsForZSet().range(PARTICIPANT_IDS_KEY_PREFIX + debateId, 0, -1);
        if (ids == null || ids.isEmpty()) return List.of();
        return ids.stream().map(id -> Integer.parseInt(id.toString())).toList();
    }

    public CachedParticipant getCachedParticipant(Integer debateId, Integer userId) {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(PARTICIPANT_KEY_PREFIX + debateId + ":" + userId);
        if (raw.isEmpty()) return null;
        return CachedParticipant.fromMap(RedisHelper.toStringMap(raw));
    }

    public Page<ParticipantResponse> getLiveParticipants(Integer debateId, ParticipantStatus status,
                                                           ParticipantRole role, ParticipantSide side,
                                                           Pageable pageable) {
        boolean hasFilter = status != null || role != null || side != null;
        if (hasFilter) {
            return getLiveParticipantsFiltered(debateId, status, role, side, pageable);
        }
        return getLiveParticipantsUnfiltered(debateId, pageable);
    }

    private Page<ParticipantResponse> getLiveParticipantsUnfiltered(Integer debateId, Pageable pageable) {
        Long total = redisTemplate.opsForZSet().zCard(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        if (total == null || total == 0) return Page.empty(pageable);

        long start = pageable.getOffset();
        long end = start + pageable.getPageSize() - 1;
        Set<Object> pageIds = redisTemplate.opsForZSet().range(PARTICIPANT_IDS_KEY_PREFIX + debateId, start, end);
        if (pageIds == null || pageIds.isEmpty()) return new PageImpl<>(List.of(), pageable, total);

        List<Integer> userIds = pageIds.stream().map(id -> Integer.parseInt(id.toString())).toList();
        Map<Integer, CachedParticipant> participants = batchGetParticipants(debateId, userIds);

        var profiles = userProfileCacheService.getOrLoadBatch(new LinkedHashSet<>(userIds));

        var content = new ArrayList<ParticipantResponse>(userIds.size());
        for (Integer uid : userIds) {
            var cached = participants.get(uid);
            if (cached == null) continue;
            content.add(buildParticipantResponse(uid, cached, profiles.get(uid)));
        }
        return new PageImpl<>(content, pageable, total);
    }

    private Page<ParticipantResponse> getLiveParticipantsFiltered(Integer debateId, ParticipantStatus status,
                                                                    ParticipantRole role, ParticipantSide side,
                                                                    Pageable pageable) {
        var userIds = getCachedParticipantIds(debateId);
        if (userIds.isEmpty()) return Page.empty(pageable);

        var matching = filterParticipants(debateId, userIds, status, role, side);
        if (matching.isEmpty()) return Page.empty(pageable);

        var sliced = PageUtils.slice(matching, pageable);
        if (sliced.isEmpty()) return new PageImpl<>(List.of(), pageable, matching.size());

        var sliceIds = new LinkedHashSet<Integer>();
        for (var p : sliced.getContent()) sliceIds.add(p.userId);
        var profiles = userProfileCacheService.getOrLoadBatch(sliceIds);

        var content = new ArrayList<ParticipantResponse>(sliced.getContent().size());
        for (var p : sliced.getContent()) {
            var profile = profiles.get(p.userId);
            content.add(buildParticipantResponse(p.userId, p.cached, profile));
        }
        return new PageImpl<>(content, pageable, matching.size());
    }

    private Map<Integer, CachedParticipant> batchGetParticipants(Integer debateId, List<Integer> userIds) {
        List<Object> rawResults = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (Integer uid : userIds) {
                    operations.opsForHash().entries(PARTICIPANT_KEY_PREFIX + debateId + ":" + uid);
                }
                return null;
            }
        });

        var result = new LinkedHashMap<Integer, CachedParticipant>();
        for (int i = 0; i < userIds.size(); i++) {
            Map<Object, Object> raw = RedisHelper.toMapEntry(rawResults.get(i));
            if (raw != null && !raw.isEmpty()) {
                result.put(userIds.get(i), CachedParticipant.fromMap(RedisHelper.toStringMap(raw)));
            }
        }
        return result;
    }

    private List<FilteredEntry> filterParticipants(Integer debateId, List<Integer> userIds,
                                                     ParticipantStatus status, ParticipantRole role, ParticipantSide side) {
        var participants = batchGetParticipants(debateId, userIds);
        return participants.entrySet().stream()
                .filter(e -> status == null || status.name().equals(e.getValue().status()))
                .filter(e -> role == null || role.name().equals(e.getValue().role()))
                .filter(e -> side == null || side.name().equals(e.getValue().side()))
                .map(e -> new FilteredEntry(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(FilteredEntry::userId))
                .toList();
    }

    private ParticipantResponse buildParticipantResponse(Integer userId, CachedParticipant cached, CachedUserProfile profile) {
        return new ParticipantResponse(
                null,
                new ParticipantResponse.UserInfo(
                        userId,
                        profile != null ? profile.firstName() : null,
                        profile != null ? profile.lastName() : null,
                        profile != null ? profile.username() : null,
                        profile != null ? profile.profilePictureId() : null),
                cached.side(),
                cached.role(),
                cached.status());
    }

    public List<Integer> getCreatorAndModeratorIds(Integer debateId) {
        var ids = getCachedParticipantIds(debateId);
        return ids.stream()
                .filter(uid -> {
                    var p = getCachedParticipant(debateId, uid);
                    return p != null && ("CREATOR".equals(p.role()) || "MODERATOR".equals(p.role()));
                })
                .toList();
    }

    public void invalidateParticipants(Integer debateId) {
        Set<Object> ids = redisTemplate.opsForZSet().range(PARTICIPANT_IDS_KEY_PREFIX + debateId, 0, -1);
        List<String> keysToDelete = new ArrayList<>();
        if (ids != null) {
            for (Object id : ids) {
                keysToDelete.add(PARTICIPANT_KEY_PREFIX + debateId + ":" + id);
            }
        }
        keysToDelete.add(PARTICIPANT_IDS_KEY_PREFIX + debateId);
        redisTemplate.delete(keysToDelete);
    }

    private record FilteredEntry(Integer userId, CachedParticipant cached) {}
}
