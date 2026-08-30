package com.founder.userservice.unit.kafka.consumer.profile;

import com.founder.userservice.kafka.consumer.profile.ProfilePictureEventConsumer;
import com.founder.userservice.kafka.inbound.profile.ProfilePictureUploadedEvent;
import com.founder.userservice.service.profile.ProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfilePictureEventConsumerTest {

    @Mock private ProfileService profileService;

    @InjectMocks private ProfilePictureEventConsumer consumer;

    @Test
    void handleProfilePictureUploaded_delegatesToProfileService() {
        var event = new ProfilePictureUploadedEvent(1, "http://cdn.example.com/pic.jpg", "1/uuid.jpg");

        consumer.handleProfilePictureUploaded(event);

        verify(profileService).updateProfilePicture(1, "http://cdn.example.com/pic.jpg");
    }

    @Test
    void unknown_eventType_logsWarning() {
        consumer.unknown("some-unknown-event");

        verifyNoInteractions(profileService);
    }
}
