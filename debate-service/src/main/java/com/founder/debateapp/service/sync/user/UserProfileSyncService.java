package com.founder.debateapp.service.sync.user;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.event.kafka.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileSyncService {

    private static final List<String> USER_EMBED_COLLECTIONS = List.of(
            "debate_sessions", "debate_participants", "debate_chat", "debate_actions"
    );

    private final MongoUserProfileRepository userProfileRepository;
    private final UserProfileCacheService userProfileCacheService;
    private final DocumentMapper documentMapper;

    public void syncUserCreated(UserCreatedEvent event) {
        UserProfileDocument doc = documentMapper.toUserProfileDocument(event);
        userProfileRepository.upsertByUserId(doc);
        log.info("UserCreated synced: userId={}", event.userId());
    }

    public void syncUserUpdated(UserUpdatedEvent event) {
        UserProfileDocument doc = documentMapper.toUserProfileDocument(event);
        userProfileRepository.upsertByUserId(doc);
        userProfileRepository.bulkUpdateUserEmbed(
                USER_EMBED_COLLECTIONS, event.userId(),
                event.firstName(), event.lastName(), event.userName()
        );
        userProfileCacheService.refreshProfile(
                event.userId(), event.firstName(), event.lastName(), event.userName(), null);
        log.info("UserUpdated synced: userId={}", event.userId());
    }

    public void syncProfileUpdated(ProfileUpdatedEvent event) {
        userProfileRepository.partialUpdate(
                event.userId(),
                event.bio(), event.education(),
                event.profilePictureId(), event.location()
        );
        userProfileCacheService.refreshProfile(
                event.userId(), null, null, null, event.profilePictureId());
        log.info("ProfileUpdated synced: userId={}", event.userId());
    }

    public void syncUserSoftDeleted(UserSoftDeletedEvent event) {
        userProfileRepository.markDeleted(event.userId());
        userProfileRepository.bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, event.userId());
        userProfileCacheService.invalidateProfile(event.userId());
        log.info("UserSoftDeleted synced: userId={}", event.userId());
    }

    public void syncUserDeleted(UserDeletedEvent event) {
        userProfileRepository.bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, event.userId());
        userProfileRepository.deleteByUserId(event.userId());
        userProfileCacheService.invalidateProfile(event.userId());
        log.info("UserDeleted synced: userId={}", event.userId());
    }
}
