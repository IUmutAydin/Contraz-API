package com.founder.userservice.kafka.consumer.club;

import com.founder.userservice.kafka.inbound.club.ClubBannerUploadedEvent;
import com.founder.userservice.kafka.inbound.club.ClubBannerDeletedEvent;
import com.founder.userservice.service.club.ClubService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "club-banner.events", groupId = "user-file-club-sync", concurrency = "1")
public class ClubBannerEventConsumer {

    private final ClubService clubService;

    @KafkaHandler
    public void handleClubBannerUploaded(ClubBannerUploadedEvent event) {
        log.info("Processing ClubBannerUploaded: clubId={}", event.clubId());
        clubService.updateBanner(event.clubId(), event.bannerUrl());
    }

    @KafkaHandler
    public void handleClubBannerDeleted(ClubBannerDeletedEvent event) {
        log.info("Processing ClubBannerDeleted: clubId={}", event.clubId());
        clubService.updateBanner(event.clubId(), null);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown club banner event received: {}", event.getClass().getName());
    }
}
