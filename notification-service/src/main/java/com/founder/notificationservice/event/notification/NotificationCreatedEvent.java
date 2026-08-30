package com.founder.notificationservice.event.notification;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;

import java.time.Instant;
import java.util.Map;

public record NotificationCreatedEvent(
        Integer id,
        NotificationCategory category,
        NotificationType notificationType,
        Integer actorUserId,
        Map<String, Object> payload,
        Instant createdAt,
        Instant readAt
) {
}
