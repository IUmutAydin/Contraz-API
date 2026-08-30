package com.founder.fileservice.kafka.consumer.club;

import com.founder.fileservice.kafka.inbound.club.ClubDeletedEvent;
import com.founder.fileservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.club.ClubAccessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "club.events", groupId = "file-club-sync", concurrency = "1")
public class ClubEventConsumer {

    private final FileCleanupService fileCleanupService;
    private final ClubAccessService clubAccessService;

    @KafkaHandler
    public void handleClubMembership(ClubMembershipEvent event) {
        clubAccessService.syncMembership(event.clubId(), event.userId(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleClubDeleted(ClubDeletedEvent event) {
        clubAccessService.deleteClub(event.clubId());
        fileCleanupService.cleanupClubBannersByClubId(event.clubId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown club event received: {}", event.getClass().getName());
    }
}
