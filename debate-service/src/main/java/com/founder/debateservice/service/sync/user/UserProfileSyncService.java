package com.founder.debateservice.service.sync.user;

import com.founder.debateservice.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileSyncService {

    private final MongoUserProfileRepository userProfileRepository;
    private final UserProfileCacheService userProfileCacheService;
    private final DocumentMapper documentMapper;
    public void syncUserCreated(UserCreatedEvent event) {
        userProfileRepository.upsertByUserId(documentMapper.toUserProfileDocument(event));
        log.info("UserCreated synced: userId={}", event.userId());
    }

    public void syncUserUpdated(UserUpdatedEvent event) {
        if (userProfileRepository.isDeactivated(event.userId())) {
            log.info("Skipped UserUpdated for deactivated user: userId={}", event.userId());
            return;
        }
        var document = documentMapper.toUserProfileDocument(event);
        if (!userProfileRepository.updateByUserId(document)) {
            log.info("Skipped UserUpdated for missing user profile: userId={}", event.userId());
            return;
        }
        userProfileRepository.propagateUserUpdate(
                event.userId(), event.firstName(), event.lastName(), event.userName());
        userProfileCacheService.refreshProfile(
                event.userId(), event.firstName(), event.lastName(), event.userName(), null);
        log.info("UserUpdated synced: userId={}", event.userId());
    }

    public void syncProfileUpdated(ProfileUpdatedEvent event) {
        if (userProfileRepository.isDeactivated(event.userId())) {
            log.info("Skipped ProfileUpdated for deactivated user: userId={}", event.userId());
            return;
        }
        if (!userProfileRepository.partialUpdate(
                event.userId(), event.bio(), event.education(),
                event.profilePictureId(), event.location())) {
            log.info("Skipped ProfileUpdated for missing user profile: userId={}", event.userId());
            return;
        }
        userProfileRepository.propagateProfilePicture(event.userId(), event.profilePictureId());
        userProfileCacheService.refreshProfile(
                event.userId(), null, null, null, event.profilePictureId());
        log.info("ProfileUpdated synced: userId={}", event.userId());
    }

    public void syncUserDeactivated(UserDeactivatedEvent event) {
        userProfileRepository.markDeactivated(event.userId());
        userProfileRepository.anonymizeAllEmbeds(event.userId());
        userProfileCacheService.invalidateProfile(event.userId());
        log.info("UserDeactivated synced: userId={}", event.userId());
    }

    public void syncUserReactivated(UserReactivatedEvent event) {
        if (!userProfileRepository.restoreProfile(
                event.userId(), event.email(), event.firstName(), event.lastName(), event.userName(),
                event.enabled(), event.bio(), event.education(), event.profilePictureId(), event.location())) {
            log.info("Skipped UserReactivated for missing user profile: userId={}", event.userId());
            return;
        }
        userProfileRepository.restoreAllEmbeds(
                event.userId(), event.firstName(), event.lastName(), event.userName(), event.profilePictureId());
        userProfileCacheService.refreshProfile(
                event.userId(), event.firstName(), event.lastName(), event.userName(), event.profilePictureId());
        log.info("UserReactivated synced: userId={}", event.userId());
    }

    public void syncUserDeleted(UserDeletedEvent event) {
        userProfileRepository.anonymizeAllEmbeds(event.userId());
        userProfileRepository.deleteByUserId(event.userId());
        userProfileCacheService.invalidateProfile(event.userId());
        log.info("UserDeleted synced: userId={}", event.userId());
    }
}
