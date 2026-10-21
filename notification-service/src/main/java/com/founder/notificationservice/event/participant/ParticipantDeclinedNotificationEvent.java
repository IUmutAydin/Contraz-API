package com.founder.notificationservice.event.participant;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record ParticipantDeclinedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer participantId,
        Integer userId,
        Integer debateId,
        String side,
        String role,
        String status,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String debateTitle
) {
}
