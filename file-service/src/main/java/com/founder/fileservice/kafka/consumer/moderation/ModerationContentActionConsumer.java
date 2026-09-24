package com.founder.fileservice.kafka.consumer.moderation;

import com.founder.fileservice.kafka.inbound.moderation.ClubBannerRemovalRequestedEvent;
import com.founder.fileservice.kafka.inbound.moderation.ProfilePictureRemovalRequestedEvent;
import com.founder.fileservice.service.club.ClubBannerService;
import com.founder.fileservice.service.profile.ProfilePictureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "moderation.file.events", groupId = "file-moderation-content-sync", concurrency = "1")
public class ModerationContentActionConsumer {

    private final ProfilePictureService profilePictureService;
    private final ClubBannerService clubBannerService;

    @KafkaHandler
    public void handle(ProfilePictureRemovalRequestedEvent event) {
        profilePictureService.deleteProfilePicture(event.userId());
    }

    @KafkaHandler
    public void handle(ClubBannerRemovalRequestedEvent event) {
        clubBannerService.deleteBanner(event.clubId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Ignored moderation event: {}", event.getClass().getSimpleName());
    }
}
