package com.founder.debateapp.kafka;

import com.founder.debateapp.event.kafka.*;
import com.founder.debateapp.service.sync.user.UserProfileSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "debate-service-group")
public class UserEventConsumer {

    private final UserProfileSyncService userProfileSyncService;

    @KafkaHandler
    public void handleUserCreated(UserCreatedEvent event, Acknowledgment ack) {
        log.info("Processing UserCreated: userId={}", event.userId());
        try {
            userProfileSyncService.syncUserCreated(event);
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserUpdated(UserUpdatedEvent event, Acknowledgment ack) {
        log.info("Processing UserUpdated: userId={}", event.userId());
        try {
            userProfileSyncService.syncUserUpdated(event);
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleProfileUpdated(ProfileUpdatedEvent event, Acknowledgment ack) {
        log.info("Processing ProfileUpdated: userId={}", event.userId());
        try {
            userProfileSyncService.syncProfileUpdated(event);
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserSoftDeleted(UserSoftDeletedEvent event, Acknowledgment ack) {
        log.info("Processing UserSoftDeleted: userId={}", event.userId());
        try {
            userProfileSyncService.syncUserSoftDeleted(event);
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event, Acknowledgment ack) {
        log.info("Processing UserDeleted: userId={}", event.userId());
        try {
            userProfileSyncService.syncUserDeleted(event);
        } finally {
            ack.acknowledge();
        }
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown event received: {}", event.getClass().getName());
    }
}
