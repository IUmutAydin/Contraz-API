package com.founder.fileservice.unit.kafka.consumer.club;

import com.founder.fileservice.kafka.consumer.club.ClubEventConsumer;
import com.founder.fileservice.kafka.inbound.club.ClubDeletedEvent;
import com.founder.fileservice.kafka.inbound.club.ClubMembershipEvent;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.club.ClubAccessService;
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
    private FileCleanupService fileCleanupService;

    @Mock
    private ClubAccessService clubAccessService;

    @InjectMocks
    private ClubEventConsumer clubEventConsumer;

    @Test
    void handleClubMembership_delegatesToClubAccessSync() {
        var event = new ClubMembershipEvent(10, 7, 2, "John", "Doe", "johndoe",
                null, "MEMBER", "ACCEPTED", "Technology Club", 1, java.util.List.of(1, 2));

        clubEventConsumer.handleClubMembership(event);

        verify(clubAccessService).syncMembership(7, 2, "MEMBER", "ACCEPTED");
    }

    @Test
    void handleClubDeleted_deletesAccessAndBanners() {
        clubEventConsumer.handleClubDeleted(new ClubDeletedEvent(7));

        verify(clubAccessService).deleteClub(7);
        verify(fileCleanupService).cleanupClubBannersByClubId(7);
    }

    @Test
    void unknown_event_doesNotInteractWithServices() {
        clubEventConsumer.unknown("some-unknown-event");

        verifyNoInteractions(fileCleanupService, clubAccessService);
    }
}
