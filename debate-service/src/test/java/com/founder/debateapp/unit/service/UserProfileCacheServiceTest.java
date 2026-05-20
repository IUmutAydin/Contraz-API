package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

    @Mock
    private MongoUserProfileRepository userProfileRepository;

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

    @Test
    void getOrLoad_cached_shouldReturnFromCache() {
        Map<Object, Object> cached = Map.of(
                "userId", "1", "firstName", "John", "lastName", "Doe",
                "username", "johndoe", "profilePictureId", "pp-1");
        when(hashOps.entries("user:profile:1")).thenReturn(cached);

        var result = service.getOrLoad(1);

        assertThat(result).isNotNull();
        assertThat(result.userId()).isEqualTo(1);
        assertThat(result.firstName()).isEqualTo("John");
        verify(userProfileRepository, never()).findByUserId(anyInt());
    }

    @Test
    void getOrLoad_notCached_shouldLoadFromMongoAndCache() {
        when(hashOps.entries("user:profile:1")).thenReturn(Map.of());

        var doc = UserProfileDocument.builder()
                .userId(1).firstName("John").lastName("Doe")
                .userName("johndoe").profilePictureId("pp-1").build();
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(doc));

        var result = service.getOrLoad(1);

        assertThat(result).isNotNull();
        assertThat(result.userId()).isEqualTo(1);
        assertThat(result.firstName()).isEqualTo("John");
        verify(hashOps).putAll(eq("user:profile:1"), anyMap());
        verify(redisTemplate).expire(eq("user:profile:1"), any(Duration.class));
    }

    @Test
    void getOrLoad_notCachedAndNotInMongo_shouldReturnNull() {
        when(hashOps.entries("user:profile:1")).thenReturn(Map.of());
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.empty());

        var result = service.getOrLoad(1);

        assertThat(result).isNull();
        verify(hashOps, never()).putAll(anyString(), anyMap());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_allCached_shouldReturnAll() {
        Set<Integer> ids = new LinkedHashSet<>(List.of(1, 2));
        Map<Object, Object> cached1 = Map.of(
                "userId", "1", "firstName", "A", "lastName", "B",
                "username", "u1", "profilePictureId", "");
        Map<Object, Object> cached2 = Map.of(
                "userId", "2", "firstName", "C", "lastName", "D",
                "username", "u2", "profilePictureId", "");
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(List.of(cached1, cached2));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(2);
        assertThat(result.get(1).firstName()).isEqualTo("A");
        assertThat(result.get(2).firstName()).isEqualTo("C");
        verify(userProfileRepository, never()).findByUserIdIn(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_someNotCached_shouldLoadMissingFromMongo() {
        Set<Integer> ids = new LinkedHashSet<>(List.of(1, 2));
        Map<Object, Object> cached1 = Map.of(
                "userId", "1", "firstName", "A", "lastName", "B",
                "username", "u1", "profilePictureId", "");
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(List.of(cached1, Map.of()));

        var doc2 = UserProfileDocument.builder()
                .userId(2).firstName("C").lastName("D")
                .userName("u2").profilePictureId("").build();
        when(userProfileRepository.findByUserIdIn(List.of(2))).thenReturn(List.of(doc2));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(2);
        assertThat(result.get(1).firstName()).isEqualTo("A");
        assertThat(result.get(2).firstName()).isEqualTo("C");
        verify(userProfileRepository).findByUserIdIn(List.of(2));
    }

    @Test
    void getOrLoadBatch_emptySet_shouldReturnEmptyMap() {
        var result = service.getOrLoadBatch(Set.of());

        assertThat(result).isEmpty();
        verify(redisTemplate, never()).executePipelined(any(org.springframework.data.redis.core.SessionCallback.class));
    }
}
