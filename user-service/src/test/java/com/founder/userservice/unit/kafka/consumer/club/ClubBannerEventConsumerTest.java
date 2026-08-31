package com.founder.userservice.unit.kafka.consumer.club;

import com.founder.userservice.kafka.consumer.club.ClubBannerEventConsumer;
import com.founder.userservice.kafka.inbound.club.ClubBannerDeletedEvent;
import com.founder.userservice.kafka.inbound.club.ClubBannerUploadedEvent;
import com.founder.userservice.service.club.ClubService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ClubBannerEventConsumerTest {

    @Mock
    private ClubService clubService;

    @InjectMocks
    private ClubBannerEventConsumer consumer;

    @Test
    void handleClubBannerUploaded_delegatesToClubService() {
        var event = new ClubBannerUploadedEvent(7, "https://cdn.example.com/banner.jpg");

        consumer.handleClubBannerUploaded(event);

        verify(clubService).updateBanner(7, "https://cdn.example.com/banner.jpg");
    }

    @Test
    void handleClubBannerDeleted_clearsBanner() {
        var event = new ClubBannerDeletedEvent(7);

        consumer.handleClubBannerDeleted(event);

        verify(clubService).updateBanner(7, null);
    }

    @Test
    void unknown_eventType_logsWarning() {
        consumer.unknown("some-unknown-event");

        verifyNoInteractions(clubService);
    }
}
