package com.founder.notificationservice.unit.kafka;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.consumer.NotificationWebSocketConsumer;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketConsumerTest {

    @Mock
    private WsPublisher wsPublisher;

    @Test
    void handleNotificationCreated_shouldUseKafkaKeyAsRecipientAndPublishEvent() {
        var consumer = new NotificationWebSocketConsumer(wsPublisher);
        var event = new NotificationCreatedEvent(
                12, NotificationCategory.SOCIAL, NotificationType.USER_FOLLOWED,
                3, Map.of("sourceUserName", "source-user"), Instant.now(), null);
        var record = new ConsumerRecord<String, NotificationCreatedEvent>(
                "notification.events", 1, 4L, "42", event);

        consumer.handleNotificationCreated(event, record);

        verify(wsPublisher).notifyUser(42, "NOTIFICATION_CREATED", event);
    }
}
