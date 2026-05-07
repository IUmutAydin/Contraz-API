package com.founder.debateapp.kafka;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.kafka.event.*;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "debate-service-group")
public class UserEventConsumer {

    private static final List<String> USER_EMBED_COLLECTIONS = List.of(
            "debate_sessions", "debate_participants", "debate_chat", "debate_actions"
    );

    private final MongoUserProfileRepository userProfileRepository;
    private final UserProfileCacheService userProfileCacheService;

    @KafkaHandler
    public void handleUserCreated(UserCreatedEvent event, Acknowledgment ack) {
        log.info("Processing UserCreated: userId={}", event.userId());
        try {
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
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserUpdated(UserUpdatedEvent event, Acknowledgment ack) {
        log.info("Processing UserUpdated: userId={}", event.userId());
        try {
            var doc = UserProfileDocument.builder()
                    .userId(event.userId())
                    .email(event.email())
                    .firstName(event.firstName())
                    .lastName(event.lastName())
                    .userName(event.userName())
                    .enabled(true)
                    .build();
            userProfileRepository.upsertByUserId(doc);
            userProfileRepository.bulkUpdateUserEmbed(
                    USER_EMBED_COLLECTIONS, event.userId(),
                    event.firstName(), event.lastName(), event.userName()
            );
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserUpdated synced: userId={}", event.userId());
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleProfileUpdated(ProfileUpdatedEvent event, Acknowledgment ack) {
        log.info("Processing ProfileUpdated: userId={}", event.userId());
        try {
            userProfileRepository.partialUpdate(
                    event.userId(),
                    event.bio(), event.education(),
                    event.profilePictureUrl(), event.location()
            );
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("ProfileUpdated synced: userId={}", event.userId());
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserSoftDeleted(UserSoftDeletedEvent event, Acknowledgment ack) {
        log.info("Processing UserSoftDeleted: userId={}", event.userId());
        try {
            userProfileRepository.markDeleted(event.userId());
            userProfileRepository.bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, event.userId());
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserSoftDeleted synced: userId={}", event.userId());
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event, Acknowledgment ack) {
        log.info("Processing UserDeleted: userId={}", event.userId());
        try {
            userProfileRepository.bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, event.userId());
            userProfileRepository.deleteByUserId(event.userId());
            userProfileCacheService.invalidateProfile(event.userId());
            log.info("UserDeleted synced: userId={}", event.userId());
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown event received: {}", event.getClass().getName());
    }
}
