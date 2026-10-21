package com.founder.debateservice.service.redis;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.repository.redis.UserProfileRedisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileCacheService {

    private final UserProfileRedisRepository userProfileRedisRepository;
    private final MongoUserProfileRepository userProfileRepository;

    public void upsertProfiles(Collection<CachedUserProfileDocument> profiles) {
        if (profiles == null || profiles.isEmpty()) return;
        userProfileRedisRepository.saveAll(profiles);
    }

    public void refreshProfile(Integer userId, String firstName, String lastName, String username, String profilePictureId) {
        userProfileRedisRepository.findById(userId).ifPresent(existing -> {
            if (firstName != null) existing.setFirstName(firstName);
            if (lastName != null) existing.setLastName(lastName);
            if (username != null) existing.setUsername(username);
            if (profilePictureId != null) existing.setProfilePictureId(profilePictureId);
            userProfileRedisRepository.save(existing);
            log.debug("Refreshed profile cache for userId={}", userId);
        });
    }

    public void invalidateProfile(Integer userId) {
        userProfileRedisRepository.deleteById(userId);
        log.debug("Invalidated profile cache for userId={}", userId);
    }

    public CachedUserProfileDocument getOrLoad(Integer userId) {
        var cached = userProfileRedisRepository.findById(userId);
        if (cached.isPresent()) {
            var cachedProfile = cached.get();
            if (cachedProfile.isProfileLoadedFromMongo()) return cachedProfile;

            var storedProfile = userProfileRepository.findByUserId(userId);
            if (storedProfile.isEmpty()) return cachedProfile;

            mergeMissingFields(cachedProfile, toDocument(storedProfile.get()));
            cachedProfile.setProfileLoadedFromMongo(true);
            userProfileRedisRepository.save(cachedProfile);
            return cachedProfile;
        }

        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) return null;

        var doc = toDocument(profile);
        upsertProfiles(List.of(doc));
        return doc;
    }

    public Map<Integer, CachedUserProfileDocument> getOrLoadBatch(Set<Integer> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();

        var result = userProfileRedisRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(
                        CachedUserProfileDocument::getUserId, doc -> doc, (a, b) -> a, LinkedHashMap::new));

        var missing = userIds.stream().filter(id -> !result.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            var loaded = userProfileRepository.findByUserIdIn(missing).stream()
                    .map(this::toDocument)
                    .toList();
            for (var doc : loaded) {
                result.put(doc.getUserId(), doc);
            }
            upsertProfiles(loaded);
        }

        return result;
    }

    private CachedUserProfileDocument toDocument(UserProfileDocument profile) {
        return CachedUserProfileDocument.builder()
                .userId(profile.getUserId())
                .firstName(profile.getFirstName())
                .lastName(profile.getLastName())
                .username(profile.getUserName())
                .profilePictureId(profile.getProfilePictureId())
                .profileLoadedFromMongo(true)
                .build();
    }

    private void mergeMissingFields(CachedUserProfileDocument cached, CachedUserProfileDocument stored) {
        if (cached.getFirstName() == null && stored.getFirstName() != null) {
            cached.setFirstName(stored.getFirstName());
        }
        if (cached.getLastName() == null && stored.getLastName() != null) {
            cached.setLastName(stored.getLastName());
        }
        if (cached.getUsername() == null && stored.getUsername() != null) {
            cached.setUsername(stored.getUsername());
        }
        if (cached.getProfilePictureId() == null && stored.getProfilePictureId() != null) {
            cached.setProfilePictureId(stored.getProfilePictureId());
        }
    }
}
