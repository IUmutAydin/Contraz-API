package com.founder.debateapp.unit.kafka.consumer.user;

import com.founder.debateapp.kafka.consumer.user.UserEventConsumer;
import com.founder.debateapp.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateapp.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateapp.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateapp.kafka.inbound.user.UserSoftDeletedEvent;
import com.founder.debateapp.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateapp.service.sync.user.UserProfileSyncService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserEventConsumerTest {

    @Mock
    private UserProfileSyncService userProfileSyncService;

    @InjectMocks
    private UserEventConsumer consumer;

    @Test
    void handleUserCreated_shouldDelegateToSyncService() {
        var event = new UserCreatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);

        consumer.handleUserCreated(event);

        verify(userProfileSyncService).syncUserCreated(event);
    }

    @Test
    void handleUserUpdated_shouldDelegateToSyncService() {
        var event = new UserUpdatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);

        consumer.handleUserUpdated(event);

        verify(userProfileSyncService).syncUserUpdated(event);
    }

    @Test
    void handleProfileUpdated_shouldDelegateToSyncService() {
        var event = new ProfileUpdatedEvent(1, "bio", "edu", "pic-1", "NYC");

        consumer.handleProfileUpdated(event);

        verify(userProfileSyncService).syncProfileUpdated(event);
    }

    @Test
    void handleUserSoftDeleted_shouldDelegateToSyncService() {
        var event = new UserSoftDeletedEvent(1);

        consumer.handleUserSoftDeleted(event);

        verify(userProfileSyncService).syncUserSoftDeleted(event);
    }

    @Test
    void handleUserDeleted_shouldDelegateToSyncService() {
        var event = new UserDeletedEvent(1);

        consumer.handleUserDeleted(event);

        verify(userProfileSyncService).syncUserDeleted(event);
    }

    @Test
    void unknown_shouldNotInteractWithSyncService() {
        var unknownEvent = "some unexpected payload";

        consumer.unknown(unknownEvent);

        verifyNoInteractions(userProfileSyncService);
    }
}
