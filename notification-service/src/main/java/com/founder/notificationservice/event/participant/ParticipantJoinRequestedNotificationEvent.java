package com.founder.notificationservice.event.participant;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record ParticipantJoinRequestedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer participantId,
        Integer userId,
        Integer debateId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String side,
        String role,
        String status,
        String debateTitle
) {
}
