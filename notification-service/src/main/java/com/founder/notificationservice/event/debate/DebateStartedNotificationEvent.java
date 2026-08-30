package com.founder.notificationservice.event.debate;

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
        Instant startedAt,
        Integer clubId,
        String clubTitle,
        String clubBannerRef
) {
    public DebateStartedNotificationEvent(Integer id, NotificationCategory category, Instant createdAt,
                                          Instant readAt, Integer debateId, String title, String format,
                                          String visibility, List<String> tags, Integer creatorId,
                                          Instant debateCreatedAt, String status, Instant startedAt) {
        this(id, category, createdAt, readAt, debateId, title, format, visibility, tags, creatorId,
                debateCreatedAt, status, startedAt, null, null, null);
    }
}
