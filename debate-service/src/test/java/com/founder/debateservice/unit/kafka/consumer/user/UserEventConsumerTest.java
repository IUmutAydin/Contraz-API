package com.founder.debateservice.unit.kafka.consumer.user;

import com.founder.debateservice.kafka.consumer.user.UserEventConsumer;
import com.founder.debateservice.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateservice.service.sync.user.UserProfileSyncService;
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
    void handleUserDeactivated_shouldDelegateToSyncService() {
        var event = new UserDeactivatedEvent(1);

        consumer.handleUserDeactivated(event);

        verify(userProfileSyncService).syncUserDeactivated(event);
    }

    @Test
    void handleUserReactivated_shouldDelegateToSyncService() {
        var event = new UserReactivatedEvent(
                1, "a@b.com", "John", "Doe", "johndoe", true,
                "bio", "edu", "pic-1", "NYC");

        consumer.handleUserReactivated(event);

        verify(userProfileSyncService).syncUserReactivated(event);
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
