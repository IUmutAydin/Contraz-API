package com.founder.notificationservice.event.debate;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record DebateCancelledNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer debateId,
        String status,
        String title,
        String format,
        String visibility
) {}
