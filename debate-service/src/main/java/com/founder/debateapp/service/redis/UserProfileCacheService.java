package com.founder.debateapp.service.redis;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileCacheService {

    private static final String PROFILE_KEY_PREFIX = "user:profile:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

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
}
