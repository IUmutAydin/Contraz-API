package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.founder.debateapp.service.redis.RedisHelper.toStringMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateLiveCacheService {

    private static final String LIVE_KEY_PREFIX = "debate:live:";
    private static final String LIVE_IDS_KEY = "debate:live:ids";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final CacheMapper cacheMapper;
    private final SessionService sessionService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;

    public void upsertLiveDebate(Integer debateId) {
        sessionService.findByDebateId(debateId)
                .ifPresent(this::cacheLiveDebate);
    }

    public void refreshLiveDebate(Integer debateId) {
        if (!isDebateCached(debateId)) return;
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

    public List<DebateListResponse> getLiveDebatesList(DebateFormat format, DebateVisibility visibility,
                                                        List<String> tags, String search) {
        var cachedDebates = getFilteredLiveDebates(format, visibility, tags, search);
        return cachedDebates.stream()
                .map(c -> {
                    int debateId = Integer.parseInt(c.id());
                    Integer participantCount = participantCacheService.isParticipantsCached(debateId)
                            ? participantCacheService.getCachedParticipantCount(debateId)
                            : null;
                    return cacheMapper.toListResponse(c).withParticipantCount(participantCount);
                })
                .toList();
    }

    @SuppressWarnings("unchecked")
    public List<CachedLiveDebate> getFilteredLiveDebates(DebateFormat format, DebateVisibility visibility,
                                                           List<String> tags, String search) {
        var ids = redisTemplate.opsForSet().members(LIVE_IDS_KEY);
        if (ids == null || ids.isEmpty()) return List.of();

        List<String> idList = ids.stream().map(Object::toString).toList();
        List<Object> rawResults = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (String id : idList) {
                    operations.opsForHash().entries(LIVE_KEY_PREFIX + id);
                }
                return null;
            }
        });

        var results = new ArrayList<CachedLiveDebate>();
        var staleIds = new ArrayList<String>();

        for (int i = 0; i < idList.size(); i++) {
            Map<Object, Object> raw = (Map<Object, Object>) rawResults.get(i);
            if (raw != null && !raw.isEmpty()) {
                var cached = CachedLiveDebate.fromMap(toStringMap(raw));
                if (matchesFilter(cached, format, visibility, tags, search)) {
                    results.add(cached);
                }
            } else {
                staleIds.add(idList.get(i));
            }
        }

        if (!staleIds.isEmpty()) {
            redisTemplate.opsForSet().remove(LIVE_IDS_KEY, staleIds.toArray());
        }

        return results;
    }

    private boolean matchesFilter(CachedLiveDebate cached, DebateFormat format, DebateVisibility visibility,
                                   List<String> tags, String search) {
        if (format != null && !format.name().equals(cached.format())) return false;
        if (visibility != null && !visibility.name().equals(cached.visibility())) return false;
        if (tags != null && !tags.isEmpty()) {
            var cachedTags = cached.tags();
            if (cachedTags == null || cachedTags.isBlank()) return false;
            var cachedTagList = Arrays.asList(cachedTags.split(","));
            for (String tag : tags) {
                if (!cachedTagList.contains(tag)) return false;
            }
        }
        if (search != null && !search.isBlank() && (cached.title() == null || !cached.title().toLowerCase().contains(search.toLowerCase())))
            return false;
        return true;
    }

    public List<Integer> getAllCachedLiveDebateIds() {
        var ids = redisTemplate.opsForSet().members(LIVE_IDS_KEY);
        if (ids == null || ids.isEmpty()) return List.of();
        return ids.stream().map(id -> Integer.parseInt(id.toString())).toList();
    }

    public void invalidateDebate(Integer debateId) {
        participantCacheService.invalidateParticipants(debateId);
        voteCacheService.invalidateVotes(debateId);
        redisTemplate.delete(LIVE_KEY_PREFIX + debateId);
        redisTemplate.opsForSet().remove(LIVE_IDS_KEY, debateId.toString());
        log.debug("Invalidated cache for debateId={}", debateId);
    }
}
