package com.founder.debateservice.kafka.consumer.club;

import com.founder.debateservice.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubDeletedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.debateservice.kafka.inbound.club.ClubUpdatedEvent;
import com.founder.debateservice.service.core.club.ClubSyncService;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "club.events", groupId = "debate-club-sync", concurrency = "1")
public class ClubEventConsumer {

    private final ClubSyncService clubSyncService;
    private final SessionService sessionService;
    private final DebateLiveCacheService liveCacheService;

    @KafkaHandler
    public void handleClubCreated(ClubCreatedEvent event) {
        clubSyncService.syncCreated(event);
    }

    @KafkaHandler
    public void handleClubUpdated(ClubUpdatedEvent event) {
        clubSyncService.syncUpdated(event);
        sessionService.updateClubSnapshot(event.clubId(), event.title(), event.bannerRef());
        liveCacheService.updateClubSnapshot(event.clubId(), event.title(), event.bannerRef());
    }

    @KafkaHandler
    public void handleClubDeleted(ClubDeletedEvent event) {
        clubSyncService.syncDeleted(event);
    }

    @KafkaHandler
    public void handleClubMembership(ClubMembershipEvent event) {
        clubSyncService.syncMembership(event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown club event received: {}", event.getClass().getName());
    }
}
