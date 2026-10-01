package com.founder.fileservice.unit.kafka.consumer.user;

import com.founder.fileservice.kafka.consumer.user.UserEventConsumer;
import com.founder.fileservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.fileservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.fileservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.fileservice.service.FileCleanupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserEventConsumerTest {

    @Mock private FileCleanupService fileCleanupService;
    @InjectMocks private UserEventConsumer userEventConsumer;

    @Test
    void handleUserDeleted_delegatesToFileCleanupService() {
        var event = new UserDeletedEvent(42);

        userEventConsumer.handleUserDeleted(event);

        verify(fileCleanupService).cleanupProfilePicturesByUserId(42);
    }

    @Test
    void handleUserDeactivated_keepsFiles() {
        userEventConsumer.handleUserDeactivated(new UserDeactivatedEvent(42));

        verifyNoInteractions(fileCleanupService);
    }

    @Test
    void handleUserReactivated_keepsFiles() {
        userEventConsumer.handleUserReactivated(new UserReactivatedEvent(
                42, "john@test.com", "John", "Doe", "johndoe", true,
                null, null, "pic-1", "Istanbul"));

        verifyNoInteractions(fileCleanupService);
    }

    @Test
    void unknown_event_doesNotThrow() {
        userEventConsumer.unknown("some-unknown-event");

        verifyNoInteractions(fileCleanupService);
    }

}
