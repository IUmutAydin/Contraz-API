package com.founder.notificationservice.kafka.consumer;

import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.inbound.UserFollowedEvent;
import com.founder.notificationservice.service.sync.NotificationEventSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "notification-service-user-sync", concurrency = "3")
public class UserNotificationConsumer {

    private final NotificationEventSyncService notificationEventSyncService;

    @KafkaHandler
    public void handleUserFollowed(UserFollowedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.USER_FOLLOWED,
                event.targetUserId(), event.sourceUserId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown user event received: {}", event.getClass().getName());
    }
}
