package com.founder.notificationservice.event.social;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record UserFollowedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Integer actorUserId,
        Instant createdAt,
        Instant readAt,
        Instant occurredAt,
        String sourceFirstName,
        String sourceLastName,
        String sourceUserName,
        String sourceProfilePictureId
) {
}
