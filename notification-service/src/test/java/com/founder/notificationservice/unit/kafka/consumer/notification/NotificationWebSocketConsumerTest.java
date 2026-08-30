package com.founder.notificationservice.unit.kafka.consumer.notification;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.kafka.consumer.notification.NotificationWebSocketConsumer;
import com.founder.notificationservice.event.club.ClubMemberInvitedNotificationEvent;
import com.founder.notificationservice.event.social.UserFollowedNotificationEvent;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketConsumerTest {

    @Mock
    private WsPublisher wsPublisher;

    @Test
    void handleUserFollowed_shouldUseKafkaKeyAsRecipientAndPublishSpecificEvent() {
        var consumer = new NotificationWebSocketConsumer(wsPublisher);
        var event = new UserFollowedNotificationEvent(
                12, NotificationCategory.SOCIAL, 3, Instant.now(), null,
                Instant.now(), "Source", "User", "source-user", "picture-3");
        var record = new ConsumerRecord<String, UserFollowedNotificationEvent>(
                "notification.events", 1, 4L, "42", event);

        consumer.handleUserFollowed(event, record);

        verify(wsPublisher).notifyUser(42, "USER_FOLLOWED", event);
    }

    @Test
    void handleClubMemberInvited_shouldPublishClubEventToKafkaRecipient() {
        var consumer = new NotificationWebSocketConsumer(wsPublisher);
        var event = new ClubMemberInvitedNotificationEvent(
                12, NotificationCategory.CLUB, Instant.now(), null,
                8, 7, 21, "Jane", "Doe", "jane-doe", null,
                "MEMBER", "INVITED", "Technology Club", 1);
        var record = new ConsumerRecord<String, ClubMemberInvitedNotificationEvent>(
                "notification.events", 1, 4L, "21", event);

        consumer.handleClubMemberInvited(event, record);

        verify(wsPublisher).notifyUser(21, "CLUB_MEMBER_INVITED", event);
    }
}
