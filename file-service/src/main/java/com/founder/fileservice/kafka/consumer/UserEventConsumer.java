package com.founder.fileservice.kafka.consumer;

import com.founder.fileservice.kafka.inbound.UserDeletedEvent;
import com.founder.fileservice.service.FileCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "file-service-user-sync", concurrency = "1")
public class UserEventConsumer {

    private final FileCleanupService fileCleanupService;

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event) {
        log.info("Processing UserDeleted: userId={}", event.userId());
        fileCleanupService.cleanupProfilePicturesByUserId(event.userId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown user event received: {}", event.getClass().getName());
    }
}
