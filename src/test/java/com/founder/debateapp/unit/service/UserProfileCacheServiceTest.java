package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private RedisProperties.Cache cacheProperties;
    @Mock private HashOperations<String, Object, Object> hashOps;

    @InjectMocks private UserProfileCacheService userProfileCacheService;

    private CachedUserProfile profile() {
        return CachedUserProfile.builder()
                .userId(1).username("testuser")
                .firstName("Ali").lastName("Veli")
                .avatarUrl(null)
                .build();
    }

    @Test
    void cacheProfile_shouldPutHashAndSetTTL() {
        when(redisProperties.getCache()).thenReturn(cacheProperties);
        when(cacheProperties.getProfileTtlSeconds()).thenReturn(7200L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);

        userProfileCacheService.cacheProfile(profile());

        verify(hashOps).putAll(eq("user:profile:1"), anyMap());
        verify(redisTemplate).expire(eq("user:profile:1"), eq(Duration.ofSeconds(7200)));
    }

    @Test
    void invalidateProfile_shouldDeleteKey() {
        userProfileCacheService.invalidateProfile(1);
        verify(redisTemplate).delete("user:profile:1");
    }

    @Test
    void isCached_shouldReturnTrue() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);
        assertThat(userProfileCacheService.isCached(1)).isTrue();
    }

    @Test
    void isCached_shouldReturnFalse() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(false);
        assertThat(userProfileCacheService.isCached(1)).isFalse();
    }
}
