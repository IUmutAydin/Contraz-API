package com.founder.userservice.kafka.consumer.profile;

import com.founder.userservice.kafka.inbound.profile.ProfilePictureUploadedEvent;
import com.founder.userservice.kafka.inbound.profile.ProfilePictureDeletedEvent;
import com.founder.userservice.service.profile.ProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "profile-picture.events", groupId = "user-file-profile-sync", concurrency = "1")
public class ProfilePictureEventConsumer {

    private final ProfileService profileService;

    @KafkaHandler
    public void handleProfilePictureUploaded(ProfilePictureUploadedEvent event) {
        log.info("Processing ProfilePictureUploaded: userId={}", event.userId());
        profileService.updateProfilePicture(event.userId(), event.profilePictureUrl());
    }

    @KafkaHandler
    public void handleProfilePictureDeleted(ProfilePictureDeletedEvent event) {
        log.info("Processing ProfilePictureDeleted: userId={}", event.userId());
        profileService.updateProfilePicture(event.userId(), null);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown profile picture event received: {}", event.getClass().getName());
    }
}
