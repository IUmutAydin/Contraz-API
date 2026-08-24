package com.founder.notificationservice.dto.response;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import lombok.Builder;

import java.time.Instant;
import java.util.Map;

@Builder
public record NotificationResponse(
        Integer id,
        NotificationCategory category,
        NotificationType notificationType,
        Integer actorUserId,
        Map<String, Object> payload,
        Instant createdAt,
        Instant readAt
) {
}
