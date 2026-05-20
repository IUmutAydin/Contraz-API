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
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;

import java.time.Duration;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserProfileCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private MongoUserProfileRepository userProfileRepository;

    @InjectMocks private UserProfileCacheService service;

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
                .userId(1).username("johndoe").firstName("John").lastName("Doe")
                .profilePictureId("http://avatar.url").build();

        service.upsertProfile(profile);

        verify(hashOps).putAll(eq("user:profile:1"), eq(profile.toMap()));
        verify(redisTemplate).expire(eq("user:profile:1"), eq(Duration.ofSeconds(43200L)));
    }

    @Test
    void upsertProfilesBatch_multipleProfiles_shouldPipelineAll() {
        var p1 = CachedUserProfile.builder().userId(1).username("a").firstName("A").build();
        var p2 = CachedUserProfile.builder().userId(2).username("b").firstName("B").build();
        var p3 = CachedUserProfile.builder().userId(3).username("c").firstName("C").build();

        service.upsertProfilesBatch(List.of(p1, p2, p3));

        verify(redisTemplate).executePipelined(any(SessionCallback.class));
    }

    @Test
    void upsertProfilesBatch_emptyCollection_shouldSkip() {
        service.upsertProfilesBatch(List.of());
        verify(redisTemplate, never()).executePipelined(any(org.springframework.data.redis.core.SessionCallback.class));
    }

    @Test
    void refreshProfile_alreadyCached_shouldPutAllNonNullFields() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);
        service.refreshProfile(1, "John", "Doe", null, null);
        verify(hashOps).putAll(eq("user:profile:1"), argThat((Map<String, String> m) ->
                "John".equals(m.get("firstName")) && "Doe".equals(m.get("lastName"))
                        && !m.containsKey("username") && !m.containsKey("profilePictureId")));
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
    void isProfileCached_trueAndFalse_shouldReturnCorrectly() {
        when(redisTemplate.hasKey("user:profile:1")).thenReturn(true);
        when(redisTemplate.hasKey("user:profile:42")).thenReturn(false);

        assertThat(service.isProfileCached(1)).isTrue();
        assertThat(service.isProfileCached(42)).isFalse();
    }

    @Test
    void getOrLoad_cached_shouldReturnFromCache() {
        when(hashOps.entries("user:profile:1")).thenReturn(Map.of(
                "userId", "1", "firstName", "John", "lastName", "Doe", "username", "johndoe", "profilePictureId", "pp-1"));
        var result = service.getOrLoad(1);
        assertThat(result).isNotNull();
        assertThat(result.firstName()).isEqualTo("John");
        verify(userProfileRepository, never()).findByUserId(anyInt());
    }

    @Test
    void getOrLoad_notCached_shouldLoadFromMongoAndCache() {
        when(hashOps.entries("user:profile:1")).thenReturn(Map.of());
        var doc = UserProfileDocument.builder().userId(1).firstName("John").lastName("Doe")
                .userName("johndoe").profilePictureId("pp-1").build();
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(doc));

        var result = service.getOrLoad(1);

        assertThat(result).isNotNull();
        assertThat(result.firstName()).isEqualTo("John");
        verify(hashOps).putAll(eq("user:profile:1"), anyMap());
    }

    @Test
    void getOrLoad_notFound_shouldReturnNull() {
        when(hashOps.entries("user:profile:1")).thenReturn(Map.of());
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.empty());
        assertThat(service.getOrLoad(1)).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_allCached_shouldReturnAllFromPipeline() {
        var ids = new LinkedHashSet<>(List.of(1, 2, 3, 4, 5));
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(List.of(
                        Map.of("userId", "1", "firstName", "A", "lastName", "B", "username", "u1", "profilePictureId", ""),
                        Map.of("userId", "2", "firstName", "C", "lastName", "D", "username", "u2", "profilePictureId", ""),
                        Map.of("userId", "3", "firstName", "E", "lastName", "F", "username", "u3", "profilePictureId", ""),
                        Map.of("userId", "4", "firstName", "G", "lastName", "H", "username", "u4", "profilePictureId", ""),
                        Map.of("userId", "5", "firstName", "I", "lastName", "J", "username", "u5", "profilePictureId", "")
                ));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(5);
        assertThat(result.get(1).firstName()).isEqualTo("A");
        assertThat(result.get(5).firstName()).isEqualTo("I");
        verify(userProfileRepository, never()).findByUserIdIn(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_mixedCacheAndMongo_shouldLoadMissingAndBatchWrite() {
        var ids = new LinkedHashSet<>(List.of(10, 20, 30));
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(List.of(
                        Map.of("userId", "10", "firstName", "Cache", "lastName", "X", "username", "cx", "profilePictureId", ""),
                        Map.of(), // 20 miss
                        Map.of()  // 30 miss
                ));

        var doc20 = UserProfileDocument.builder().userId(20).firstName("Mongo").lastName("Y")
                .userName("my").profilePictureId("").build();
        var doc30 = UserProfileDocument.builder().userId(30).firstName("Mongo").lastName("Z")
                .userName("mz").profilePictureId("").build();
        when(userProfileRepository.findByUserIdIn(List.of(20, 30))).thenReturn(List.of(doc20, doc30));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(3);
        assertThat(result.get(10).firstName()).isEqualTo("Cache");
        assertThat(result.get(20).firstName()).isEqualTo("Mongo");
        assertThat(result.get(30).firstName()).isEqualTo("Mongo");
        verify(userProfileRepository).findByUserIdIn(List.of(20, 30));
            verify(redisTemplate, times(2)).executePipelined(any(org.springframework.data.redis.core.SessionCallback.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_allMissingSomeNotFoundInMongo_shouldReturnOnlyFound() {
        var ids = new LinkedHashSet<>(List.of(1, 2, 3));
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(List.of(Map.of(), Map.of(), Map.of()));

        var doc1 = UserProfileDocument.builder().userId(1).firstName("Only").lastName("One")
                .userName("oo").profilePictureId("").build();
        when(userProfileRepository.findByUserIdIn(List.of(1, 2, 3))).thenReturn(List.of(doc1));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(1);
        assertThat(result.get(1).firstName()).isEqualTo("Only");
        assertThat(result).doesNotContainKeys(2, 3);
    }

    @Test
    void getOrLoadBatch_emptySet_shouldReturnEmptyMap() {
        assertThat(service.getOrLoadBatch(Set.of())).isEmpty();
        verify(redisTemplate, never()).executePipelined(any(org.springframework.data.redis.core.SessionCallback.class));
    }

    @Test
    void getOrLoadBatch_nullSet_shouldReturnEmptyMap() {
        assertThat(service.getOrLoadBatch(null)).isEmpty();
        verify(redisTemplate, never()).executePipelined(any(org.springframework.data.redis.core.SessionCallback.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getOrLoadBatch_orderingConsistency_acrossLargeSet() {
        var ids = new LinkedHashSet<Integer>();
        for (int i = 1; i <= 50; i++) ids.add(i);

        List<Object> pipelineResults = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            pipelineResults.add(Map.of("userId", String.valueOf(i), "firstName", "User" + i,
                    "lastName", "L", "username", "u" + i, "profilePictureId", ""));
        }
        when(redisTemplate.executePipelined(any(org.springframework.data.redis.core.SessionCallback.class)))
                .thenReturn(pipelineResults);

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(50);
        for (int i = 1; i <= 50; i++) {
            assertThat(result.get(i).firstName()).isEqualTo("User" + i);
        }
    }
}
