package com.founder.debateapp.kafka.consumer;

import com.founder.debateapp.kafka.inbound.*;
import com.founder.debateapp.service.sync.user.UserProfileSyncService;
import com.founder.debateapp.service.document.SocialRelationDocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "debate-service-group", concurrency = "3")
public class UserEventConsumer {

    private final UserProfileSyncService userProfileSyncService;
    private final SocialRelationDocumentService socialRelationDocumentService;

    @KafkaHandler
    public void handleUserCreated(UserCreatedEvent event) {
        log.info("Processing UserCreated: userId={}", event.userId());
        userProfileSyncService.syncUserCreated(event);
    }

    @KafkaHandler
    public void handleUserUpdated(UserUpdatedEvent event) {
        log.info("Processing UserUpdated: userId={}", event.userId());
        userProfileSyncService.syncUserUpdated(event);
    }

    @KafkaHandler
    public void handleProfileUpdated(ProfileUpdatedEvent event) {
        log.info("Processing ProfileUpdated: userId={}", event.userId());
        userProfileSyncService.syncProfileUpdated(event);
    }

    @KafkaHandler
    public void handleUserSoftDeleted(UserSoftDeletedEvent event) {
        log.info("Processing UserSoftDeleted: userId={}", event.userId());
        userProfileSyncService.syncUserSoftDeleted(event);
    }

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event) {
        log.info("Processing UserDeleted: userId={}", event.userId());
        userProfileSyncService.syncUserDeleted(event);
    }

    @KafkaHandler
    public void handleUserFollowed(UserFollowedEvent event) {
        socialRelationDocumentService.syncFollow(event);
    }

    @KafkaHandler
    public void handleUserUnfollowed(UserUnfollowedEvent event) {
        socialRelationDocumentService.syncUnfollow(event);
    }

    @KafkaHandler
    public void handleUserBlocked(UserBlockedEvent event) {
        socialRelationDocumentService.syncBlock(event);
    }

    @KafkaHandler
    public void handleUserUnblocked(UserUnblockedEvent event) {
        socialRelationDocumentService.syncUnblock(event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown event received: {}", event.getClass().getName());
    }
}
