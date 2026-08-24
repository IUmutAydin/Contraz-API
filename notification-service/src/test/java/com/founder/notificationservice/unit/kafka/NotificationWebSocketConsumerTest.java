package com.founder.notificationservice.unit.kafka;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.kafka.consumer.NotificationWebSocketConsumer;
import com.founder.notificationservice.event.UserFollowedNotificationEvent;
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
}
