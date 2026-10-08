package com.founder.debateservice.kafka.consumer.user;

import com.founder.debateservice.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateservice.service.sync.user.UserProfileSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "debate-user-sync", concurrency = "1")
public class UserEventConsumer {

    private final UserProfileSyncService userProfileSyncService;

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
    public void handleUserDeactivated(UserDeactivatedEvent event) {
        log.info("Processing UserDeactivated: userId={}", event.userId());
        userProfileSyncService.syncUserDeactivated(event);
    }

    @KafkaHandler
    public void handleUserReactivated(UserReactivatedEvent event) {
        log.info("Processing UserReactivated: userId={}", event.userId());
        userProfileSyncService.syncUserReactivated(event);
    }

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event) {
        log.info("Processing UserDeleted: userId={}", event.userId());
        userProfileSyncService.syncUserDeleted(event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown event received: {}", event.getClass().getName());
    }
}
