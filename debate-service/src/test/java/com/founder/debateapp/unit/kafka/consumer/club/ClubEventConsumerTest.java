package com.founder.debateapp.unit.kafka.consumer.club;

import com.founder.debateapp.kafka.consumer.club.ClubEventConsumer;
import com.founder.debateapp.kafka.inbound.club.ClubCreatedEvent;
import com.founder.debateapp.service.core.club.ClubSyncService;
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
    void unknown_event_doesNotInteractWithClubSyncService() {
        consumer.unknown("some-unknown-event");

        verifyNoInteractions(clubSyncService);
    }
}
