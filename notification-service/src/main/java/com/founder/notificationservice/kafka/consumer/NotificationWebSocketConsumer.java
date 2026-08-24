package com.founder.notificationservice.kafka.consumer;

import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "notification.events", groupId = "notification-service-ws-sync", concurrency = "3")
public class NotificationWebSocketConsumer {

    private final WsPublisher wsPublisher;

    @KafkaHandler
    public void handleNotificationCreated(NotificationCreatedEvent event, ConsumerRecord<?, ?> record) {
        var recipientUserId = Integer.valueOf(String.valueOf(record.key()));
        wsPublisher.notifyUser(recipientUserId, "NOTIFICATION_CREATED", event);
        log.debug("Published notification over WebSocket: notificationId={}, recipientUserId={}",
                event.id(), recipientUserId);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Notification WebSocket consumer ignored event: {}", event.getClass().getName());
    }
}
