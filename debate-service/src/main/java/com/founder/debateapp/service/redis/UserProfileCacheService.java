package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;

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

    public void refreshProfile(Integer userId, String firstName, String lastName, String username, String profilePictureId) {
        if (!isProfileCached(userId)) {
            return;
        }
        String key = PROFILE_KEY_PREFIX + userId;
        if (firstName != null) redisTemplate.opsForHash().put(key, "firstName", firstName);
        if (lastName != null) redisTemplate.opsForHash().put(key, "lastName", lastName);
        if (username != null) redisTemplate.opsForHash().put(key, "username", username);
        if (profilePictureId != null) redisTemplate.opsForHash().put(key, "profilePictureId", profilePictureId);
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

        var result = new LinkedHashMap<Integer, CachedUserProfile>();
        var missing = new ArrayList<Integer>();

        for (Integer userId : userIds) {
            String key = PROFILE_KEY_PREFIX + userId;
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(key);
            if (!raw.isEmpty()) {
                result.put(userId, CachedUserProfile.fromMap(toStringMap(raw)));
            } else {
                missing.add(userId);
            }
        }

        if (!missing.isEmpty()) {
            for (Integer userId : missing) {
                var profile = userProfileRepository.findByUserId(userId).orElse(null);
                if (profile == null) continue;
                var cached = CachedUserProfile.builder()
                        .userId(profile.getUserId())
                        .firstName(profile.getFirstName())
                        .lastName(profile.getLastName())
                        .username(profile.getUserName())
                        .profilePictureId(profile.getProfilePictureId())
                        .build();
                upsertProfile(cached);
                result.put(userId, cached);
            }
        }

        return result;
    }

    private Map<String, String> toStringMap(Map<Object, Object> raw) {
        Map<String, String> result = new HashMap<>();
        raw.forEach((k, v) -> result.put(k.toString(), v != null ? v.toString() : ""));
        return result;
    }
}
