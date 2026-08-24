package com.founder.notificationservice.event;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;
import java.util.List;

public record DebateStartedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer debateId,
        String title,
        String format,
        String visibility,
        List<String> tags,
        Integer creatorId,
        Instant debateCreatedAt,
        String status,
        Instant startedAt
) {
}
