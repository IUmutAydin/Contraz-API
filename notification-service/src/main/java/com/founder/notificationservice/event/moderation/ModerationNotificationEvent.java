package com.founder.notificationservice.event.moderation;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;

import java.time.Instant;

public record ModerationNotificationEvent(
        Integer id,
        NotificationCategory category,
        NotificationType notificationType,
        String decision,
        Instant endsAt,
        Instant createdAt,
        Instant readAt
) {
}
