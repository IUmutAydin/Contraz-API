package com.founder.notificationservice.kafka.consumer.moderation;

import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.inbound.moderation.ModerationUserActionAppliedEvent;
import com.founder.notificationservice.service.notification.NotificationEventSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "moderation.events", groupId = "notification-moderation-sync", concurrency = "3")
public class ModerationNotificationConsumer {

    private final NotificationEventSyncService notificationEventSyncService;

    @KafkaHandler
    public void handleUserAction(ModerationUserActionAppliedEvent event, ConsumerRecord<?, ?> record) {
        if (event.targetUserId() == null || event.decision() == null) {
            return;
        }

        NotificationType notificationType = null;
        if ("WARNING".equals(event.decision())) {
            notificationType = NotificationType.MODERATION_WARNING;
        } else if ("TEMP_BAN".equals(event.decision())) {
            notificationType = NotificationType.MODERATION_TEMP_BAN;
        } else if ("PERMANENT_BAN".equals(event.decision())) {
            notificationType = NotificationType.MODERATION_PERMANENT_BAN;
        }
        if (notificationType == null) {
            log.warn("Ignored unknown moderation decision: {}", event.decision());
            return;
        }

        notificationEventSyncService.save(event, record, notificationType, event.targetUserId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Ignored unknown moderation notification event: {}", event.getClass().getName());
    }
}
