package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;

import static com.founder.debateapp.service.redis.RedisHelper.toStringMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileCacheService {

    private static final String PROFILE_KEY_PREFIX = "user:profile:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final MongoUserProfileRepository userProfileRepository;

    public void upsertProfile(CachedUserProfile profile) {
        String key = PROFILE_KEY_PREFIX + profile.userId();
        long ttlSeconds = redisProperties.getCache().getProfileTtlSeconds();

        redisTemplate.opsForHash().putAll(key, profile.toMap());
        redisTemplate.expire(key, Duration.ofSeconds(ttlSeconds));
        log.debug("Upserted profile cache for userId={}", profile.userId());
    }

    public void upsertProfilesBatch(Collection<CachedUserProfile> profiles) {
        if (profiles == null || profiles.isEmpty()) return;
        long ttlSeconds = redisProperties.getCache().getProfileTtlSeconds();
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (var profile : profiles) {
                    String key = PROFILE_KEY_PREFIX + profile.userId();
                    operations.opsForHash().putAll(key, profile.toMap());
                    operations.expire(key, Duration.ofSeconds(ttlSeconds));
                }
                return null;
            }
        });
    }

    public void refreshProfile(Integer userId, String firstName, String lastName, String username, String profilePictureId) {
        if (!isProfileCached(userId)) {
            return;
        }
        String key = PROFILE_KEY_PREFIX + userId;
        Map<String, String> fields = new HashMap<>();
        if (firstName != null) fields.put("firstName", firstName);
        if (lastName != null) fields.put("lastName", lastName);
        if (username != null) fields.put("username", username);
        if (profilePictureId != null) fields.put("profilePictureId", profilePictureId);
        if (!fields.isEmpty()) {
            redisTemplate.opsForHash().putAll(key, fields);
        }
        log.debug("Refreshed profile cache for userId={}", userId);
    }

    public void invalidateProfile(Integer userId) {
        redisTemplate.delete(PROFILE_KEY_PREFIX + userId);
        log.debug("Invalidated profile cache for userId={}", userId);
    }

    public boolean isProfileCached(Integer userId) {
        return redisTemplate.hasKey(PROFILE_KEY_PREFIX + userId);
    }

    public CachedUserProfile getOrLoad(Integer userId) {
        String key = PROFILE_KEY_PREFIX + userId;
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(key);
        if (!raw.isEmpty()) {
            return CachedUserProfile.fromMap(toStringMap(raw));
        }

        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) {
            return null;
        }

        var cached = CachedUserProfile.builder()
                .userId(profile.getUserId())
                .firstName(profile.getFirstName())
                .lastName(profile.getLastName())
                .username(profile.getUserName())
                .profilePictureId(profile.getProfilePictureId())
                .build();
        upsertProfile(cached);
        return cached;
    }

    public Map<Integer, CachedUserProfile> getOrLoadBatch(Set<Integer> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();

        var idList = new ArrayList<>(userIds);
        var result = new LinkedHashMap<Integer, CachedUserProfile>();
        var missing = new ArrayList<Integer>();

        List<Object> rawResults = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (Integer userId : idList) {
                    operations.opsForHash().entries(PROFILE_KEY_PREFIX + userId);
                }
                return null;
            }
        });

        for (int i = 0; i < idList.size(); i++) {
            @SuppressWarnings("unchecked")
            Map<Object, Object> raw = (Map<Object, Object>) rawResults.get(i);
            if (raw != null && !raw.isEmpty()) {
                result.put(idList.get(i), CachedUserProfile.fromMap(toStringMap(raw)));
            } else {
                missing.add(idList.get(i));
            }
        }

        if (!missing.isEmpty()) {
            var profiles = userProfileRepository.findByUserIdIn(missing);
            var toCache = new ArrayList<CachedUserProfile>();
            for (var profile : profiles) {
                var cached = CachedUserProfile.builder()
                        .userId(profile.getUserId())
                        .firstName(profile.getFirstName())
                        .lastName(profile.getLastName())
                        .username(profile.getUserName())
                        .profilePictureId(profile.getProfilePictureId())
                        .build();
                toCache.add(cached);
                result.put(profile.getUserId(), cached);
            }
            if (!toCache.isEmpty()) {
                upsertProfilesBatch(toCache);
            }
        }

        return result;
    }
}
