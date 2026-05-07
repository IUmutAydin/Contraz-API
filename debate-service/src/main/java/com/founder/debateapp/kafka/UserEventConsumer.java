package com.founder.debateapp.kafka;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.kafka.event.*;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventConsumer {

    private static final String[] USER_EMBED_COLLECTIONS = {
            "debate_sessions", "debate_participants", "debate_chat", "debate_actions"
    };

    private final MongoUserProfileRepository userProfileRepository;
    private final UserProfileCacheService userProfileCacheService;
    private final SyncErrorHandler syncErrorHandler;

    @KafkaListener(topics = "user.events")
    public void consume(Object event) {
        if (event instanceof UserCreatedEvent e) handleUserCreated(e);
        else if (event instanceof UserUpdatedEvent e) handleUserUpdated(e);
        else if (event instanceof ProfileUpdatedEvent e) handleProfileUpdated(e);
        else if (event instanceof UserSoftDeletedEvent e) handleUserSoftDeleted(e);
        else if (event instanceof UserDeletedEvent e) handleUserDeleted(e);
        else log.warn("Unknown event type: {}", event.getClass().getName());
    }

    private void handleUserCreated(UserCreatedEvent event) {
        syncErrorHandler.handle("UserCreated[userId=" + event.userId() + "]", () -> {
            var doc = UserProfileDocument.builder()
                    .userId(event.userId())
                    .email(event.email())
                    .firstName(event.firstName())
                    .lastName(event.lastName())
                    .userName(event.userName())
                    .enabled(true)
                    .deleted(false)
                    .build();
            userProfileRepository.upsertByUserId(doc);
            log.info("UserCreated synced: userId={}", event.userId());
        });
    }

    private void handleUserUpdated(UserUpdatedEvent event) {
        syncErrorHandler.handle("UserUpdated[userId=" + event.userId() + "]", () -> {
            var doc = UserProfileDocument.builder()
                    .userId(event.userId())
                    .email(event.email())
                    .firstName(event.firstName())
                    .lastName(event.lastName())
                    .userName(event.userName())
                    .enabled(true)
                    .build();
            userProfileRepository.upsertByUserId(doc);

            for (String collection : USER_EMBED_COLLECTIONS) {
                userProfileRepository.updateManyUserEmbed(
                        collection, event.userId(),
                        event.firstName(), event.lastName(), event.userName()
                );
            }

            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserUpdated synced: userId={}", event.userId());
        });
    }

    private void handleProfileUpdated(ProfileUpdatedEvent event) {
        syncErrorHandler.handle("ProfileUpdated[userId=" + event.userId() + "]", () -> {
            userProfileRepository.partialUpdate(
                    event.userId(),
                    event.bio(), event.education(),
                    event.profilePictureUrl(), event.location()
            );
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("ProfileUpdated synced: userId={}", event.userId());
        });
    }

    private void handleUserSoftDeleted(UserSoftDeletedEvent event) {
        syncErrorHandler.handle("UserSoftDeleted[userId=" + event.userId() + "]", () -> {
            userProfileRepository.markDeleted(event.userId());

            for (String collection : USER_EMBED_COLLECTIONS) {
                userProfileRepository.anonymizeUserEmbed(collection, event.userId());
            }

            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserSoftDeleted synced: userId={}", event.userId());
        });
    }

    private void handleUserDeleted(UserDeletedEvent event) {
        syncErrorHandler.handle("UserDeleted[userId=" + event.userId() + "]", () -> {
            for (String collection : USER_EMBED_COLLECTIONS) {
                userProfileRepository.anonymizeUserEmbed(collection, event.userId());
            }

            userProfileRepository.deleteByUserId(event.userId());
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserDeleted synced: userId={}", event.userId());
        });
    }
}
