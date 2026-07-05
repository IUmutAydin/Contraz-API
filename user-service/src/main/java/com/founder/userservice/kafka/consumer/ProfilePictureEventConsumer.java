package com.founder.userservice.kafka.consumer;

import com.founder.userservice.kafka.inbound.ProfilePictureUploadedEvent;
import com.founder.userservice.service.ProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "profile-picture.events", groupId = "user-service-pp-sync", concurrency = "1")
public class ProfilePictureEventConsumer {

    private final ProfileService profileService;

    @KafkaHandler
    public void handleProfilePictureUploaded(ProfilePictureUploadedEvent event) {
        log.info("Processing ProfilePictureUploaded: userId={}", event.userId());
        profileService.updateProfilePicture(event.userId(), event.profilePictureUrl());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown profile picture event received: {}", event.getClass().getName());
    }
}
