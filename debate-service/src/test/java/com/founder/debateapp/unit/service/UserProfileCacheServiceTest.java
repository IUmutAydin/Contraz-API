package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserProfileCacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private RedisProperties redisProperties;

    @Mock
    private HashOperations<String, Object, Object> hashOps;

    @InjectMocks
    private UserProfileCacheService service;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setProfileTtlSeconds(43200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
    }

    @Test
    void upsertProfile_validProfile_shouldPutAllAndExpire() {
        var profile = CachedUserProfile.builder()
                .userId(1)
                .username("johndoe")
                .firstName("John")
                .lastName("Doe")
                .profilePictureId("http://avatar.url")
                .build();

        service.upsertProfile(profile);

        verify(hashOps).putAll(eq("user:profile:1"), eq(profile.toMap()));
        verify(redisTemplate).expire(eq("user:profile:1"), eq(Duration.ofSeconds(43200L)));
    }

    @Test
    void refreshProfile_alreadyCached_shouldUpdateNonNullFields() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);

        service.refreshProfile(1, "John", "Doe", null, null);

        verify(hashOps).put("user:profile:1", "firstName", "John");
        verify(hashOps).put("user:profile:1", "lastName", "Doe");
        verify(hashOps, never()).put(eq("user:profile:1"), eq("username"), any());
        verify(hashOps, never()).put(eq("user:profile:1"), eq("profilePictureId"), any());
    }

    @Test
    void refreshProfile_allFieldsProvided_shouldUpdateAll() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);

        service.refreshProfile(1, "Jane", "Smith", "janesmith", "http://new.avatar");

        verify(hashOps).put("user:profile:1", "firstName", "Jane");
        verify(hashOps).put("user:profile:1", "lastName", "Smith");
        verify(hashOps).put("user:profile:1", "username", "janesmith");
        verify(hashOps).put("user:profile:1", "profilePictureId", "http://new.avatar");
    }

    @Test
    void refreshProfile_notCached_shouldSkip() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(false);

        service.refreshProfile(1, "John", "Doe", "johndoe", "http://avatar");

        verifyNoInteractions(hashOps);
    }

    @Test
    void invalidateProfile_validUserId_shouldDeleteKey() {
        service.invalidateProfile(1);

        verify(redisTemplate).delete("user:profile:1");
    }

    @Test
    void isProfileCached_keyExists_shouldReturnTrue() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);

        var result = service.isProfileCached(1);

        assertThat(result).isTrue();
    }

    @Test
    void isProfileCached_keyNotExists_shouldReturnFalse() {
        when(redisTemplate.hasKey("user:profile:42")).thenReturn(false);

        var result = service.isProfileCached(42);

        assertThat(result).isFalse();
    }
}
