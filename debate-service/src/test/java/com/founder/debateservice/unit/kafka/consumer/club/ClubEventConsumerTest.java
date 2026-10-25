package com.founder.debateservice.unit.kafka.consumer.club;

import com.founder.debateservice.kafka.consumer.club.ClubEventConsumer;
import com.founder.debateservice.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateservice.kafka.inbound.club.ClubUpdatedEvent;
import com.founder.debateservice.service.core.club.ClubSyncService;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ClubEventConsumerTest {

    @Mock
    private ClubSyncService clubSyncService;
    @Mock
    private SessionService sessionService;
    @Mock
    private DebateLiveCacheService liveCacheService;

    @InjectMocks
    private ClubEventConsumer consumer;

    @Test
    void handleClubCreated_delegatesToClubSyncService() {
        var event = new ClubCreatedEvent(7, "Club", "Description", "Rules", "banner",
                "PUBLIC", 42, false);

        consumer.handleClubCreated(event);

        verify(clubSyncService).syncCreated(event);
    }

    @Test
    void handleClubUpdated_delegatesToPostgresMongoAndRedisServices() {
        var event = new ClubUpdatedEvent(7, "Updated", "Description", "Rules", "banner-2",
                "PUBLIC", 42, false);

        consumer.handleClubUpdated(event);

        verify(clubSyncService).syncUpdated(event);
        verify(sessionService).updateClubSnapshot(7, "Updated", "banner-2");
        verify(liveCacheService).updateClubSnapshot(7, "Updated", "banner-2");
    }

    @Test
    void unknown_event_doesNotInteractWithClubSyncService() {
        consumer.unknown("some-unknown-event");

        verifyNoInteractions(clubSyncService);
    }
}
