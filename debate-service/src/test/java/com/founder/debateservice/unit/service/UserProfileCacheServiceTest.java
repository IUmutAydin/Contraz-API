package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.repository.redis.UserProfileRedisRepository;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileCacheServiceTest {

    @Mock private UserProfileRedisRepository userProfileRedisRepository;
    @Mock private MongoUserProfileRepository userProfileRepository;

    private UserProfileCacheService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileCacheService(userProfileRedisRepository, userProfileRepository);
    }

    private CachedUserProfileDocument createCachedProfile(Integer userId, String firstName, String lastName, String username, String ppId) {
        return CachedUserProfileDocument.builder()
                .userId(userId)
                .firstName(firstName)
                .lastName(lastName)
                .username(username)
                .profilePictureId(ppId)
                .profileLoadedFromMongo(true)
                .build();
    }

    @Test
    void upsertProfiles_validProfiles_shouldSaveAllViaRepository() {
        var p1 = createCachedProfile(1, "John", "Doe", "johndoe", "pp-1");
        var p2 = createCachedProfile(2, "Jane", "Smith", "janesmith", "pp-2");

        service.upsertProfiles(List.of(p1, p2));

        verify(userProfileRedisRepository).saveAll(List.of(p1, p2));
    }

    @Test
    void upsertProfiles_nullCollection_shouldSkip() {
        service.upsertProfiles(null);

        verify(userProfileRedisRepository, never()).saveAll(any());
    }

    @Test
    void upsertProfiles_emptyCollection_shouldSkip() {
        service.upsertProfiles(List.of());

        verify(userProfileRedisRepository, never()).saveAll(any());
    }

    @Test
    void refreshProfile_alreadyCached_shouldUpdateOnlyNonNullFields() {
        var existing = createCachedProfile(1, "OldFirst", "OldLast", "olduser", "old-pp");
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.of(existing));

        service.refreshProfile(1, "NewFirst", "NewLast", null, null);

        verify(userProfileRedisRepository).save(existing);
        assertThat(existing.getFirstName()).isEqualTo("NewFirst");
        assertThat(existing.getLastName()).isEqualTo("NewLast");
        assertThat(existing.getUsername()).isEqualTo("olduser");
        assertThat(existing.getProfilePictureId()).isEqualTo("old-pp");
    }

    @Test
    void refreshProfile_notCached_shouldSkip() {
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.empty());

        service.refreshProfile(1, "John", "Doe", "johndoe", "pp-1");

        verify(userProfileRedisRepository, never()).save(any());
    }

    @Test
    void refreshProfile_updateAllFields_shouldOverwriteAll() {
        var existing = createCachedProfile(1, "OldFirst", "OldLast", "olduser", "old-pp");
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.of(existing));

        service.refreshProfile(1, "NewFirst", "NewLast", "newuser", "new-pp");

        verify(userProfileRedisRepository).save(existing);
        assertThat(existing.getFirstName()).isEqualTo("NewFirst");
        assertThat(existing.getLastName()).isEqualTo("NewLast");
        assertThat(existing.getUsername()).isEqualTo("newuser");
        assertThat(existing.getProfilePictureId()).isEqualTo("new-pp");
    }

    @Test
    void invalidateProfile_shouldDeleteById() {
        service.invalidateProfile(1);

        verify(userProfileRedisRepository).deleteById(1);
    }

    @Test
    void getOrLoad_cached_shouldReturnFromCache() {
        var cached = createCachedProfile(1, "John", "Doe", "johndoe", "pp-1");
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.of(cached));

        var result = service.getOrLoad(1);

        assertThat(result).isNotNull();
        assertThat(result.getFirstName()).isEqualTo("John");
        verify(userProfileRepository, never()).findByUserId(anyInt());
    }

    @Test
    void getOrLoad_cachedProfileMissingFields_shouldLoadMissingValuesFromMongo() {
        var cached = createCachedProfile(1, null, "Doe", null, null);
        cached.setProfileLoadedFromMongo(false);
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.of(cached));
        var stored = UserProfileDocument.builder().userId(1).firstName("John").lastName("Doe")
                .userName("johndoe").profilePictureId("pp-1").build();
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(stored));

        var result = service.getOrLoad(1);

        assertThat(result.getFirstName()).isEqualTo("John");
        assertThat(result.getLastName()).isEqualTo("Doe");
        assertThat(result.getUsername()).isEqualTo("johndoe");
        assertThat(result.getProfilePictureId()).isEqualTo("pp-1");
        assertThat(result.isProfileLoadedFromMongo()).isTrue();
        verify(userProfileRedisRepository).save(cached);
        verify(userProfileRepository).findByUserId(1);
    }

    @Test
    void getOrLoad_notCached_shouldLoadFromMongoAndCache() {
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.empty());
        var doc = UserProfileDocument.builder().userId(1).firstName("John").lastName("Doe")
                .userName("johndoe").profilePictureId("pp-1").build();
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.of(doc));

        var result = service.getOrLoad(1);

        assertThat(result).isNotNull();
        assertThat(result.getFirstName()).isEqualTo("John");
        assertThat(result.isProfileLoadedFromMongo()).isTrue();
        verify(userProfileRedisRepository).saveAll(any());
    }

    @Test
    void getOrLoad_notFound_shouldReturnNull() {
        when(userProfileRedisRepository.findById(1)).thenReturn(Optional.empty());
        when(userProfileRepository.findByUserId(1)).thenReturn(Optional.empty());

        assertThat(service.getOrLoad(1)).isNull();
    }

    @Test
    void getOrLoadBatch_allCached_shouldReturnAllFromRedis() {
        var ids = new LinkedHashSet<>(List.of(1, 2, 3));
        var p1 = createCachedProfile(1, "A", "B", "u1", "");
        var p2 = createCachedProfile(2, "C", "D", "u2", "");
        var p3 = createCachedProfile(3, "E", "F", "u3", "");
        when(userProfileRedisRepository.findAllById(ids)).thenReturn(List.of(p1, p2, p3));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(3);
        assertThat(result.get(1).getFirstName()).isEqualTo("A");
        assertThat(result.get(3).getFirstName()).isEqualTo("E");
        verify(userProfileRepository, never()).findByUserIdIn(any());
    }

    @Test
    void getOrLoadBatch_mixedCacheAndMongo_shouldLoadMissingAndSave() {
        var ids = new LinkedHashSet<>(List.of(10, 20, 30));
        var cached10 = createCachedProfile(10, "Cache", "X", "cx", "");
        when(userProfileRedisRepository.findAllById(ids)).thenReturn(List.of(cached10));

        var doc20 = UserProfileDocument.builder().userId(20).firstName("Mongo").lastName("Y")
                .userName("my").profilePictureId("").build();
        var doc30 = UserProfileDocument.builder().userId(30).firstName("Mongo").lastName("Z")
                .userName("mz").profilePictureId("").build();
        when(userProfileRepository.findByUserIdIn(List.of(20, 30))).thenReturn(List.of(doc20, doc30));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(3);
        assertThat(result.get(10).getFirstName()).isEqualTo("Cache");
        assertThat(result.get(20).getFirstName()).isEqualTo("Mongo");
        assertThat(result.get(30).getFirstName()).isEqualTo("Mongo");
        verify(userProfileRepository).findByUserIdIn(List.of(20, 30));
    }

    @Test
    void getOrLoadBatch_allMissingSomeNotFoundInMongo_shouldReturnOnlyFound() {
        var ids = new LinkedHashSet<>(List.of(1, 2, 3));
        when(userProfileRedisRepository.findAllById(ids)).thenReturn(List.of());

        var doc1 = UserProfileDocument.builder().userId(1).firstName("Only").lastName("One")
                .userName("oo").profilePictureId("").build();
        when(userProfileRepository.findByUserIdIn(List.of(1, 2, 3))).thenReturn(List.of(doc1));

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(1);
        assertThat(result.get(1).getFirstName()).isEqualTo("Only");
        assertThat(result).doesNotContainKeys(2, 3);
    }

    @Test
    void getOrLoadBatch_emptySet_shouldReturnEmptyMap() {
        assertThat(service.getOrLoadBatch(Set.of())).isEmpty();
        verify(userProfileRedisRepository, never()).findAllById(any());
    }

    @Test
    void getOrLoadBatch_nullSet_shouldReturnEmptyMap() {
        assertThat(service.getOrLoadBatch(null)).isEmpty();
        verify(userProfileRedisRepository, never()).findAllById(any());
    }

    @Test
    void getOrLoadBatch_orderingConsistency_acrossLargeSet() {
        var ids = new LinkedHashSet<Integer>();
        var profiles = new java.util.ArrayList<CachedUserProfileDocument>();
        for (int i = 1; i <= 50; i++) {
            ids.add(i);
            profiles.add(createCachedProfile(i, "User" + i, "L", "u" + i, ""));
        }
        when(userProfileRedisRepository.findAllById(ids)).thenReturn(profiles);

        var result = service.getOrLoadBatch(ids);

        assertThat(result).hasSize(50);
        for (int i = 1; i <= 50; i++) {
            assertThat(result.get(i).getFirstName()).isEqualTo("User" + i);
        }
    }
}
