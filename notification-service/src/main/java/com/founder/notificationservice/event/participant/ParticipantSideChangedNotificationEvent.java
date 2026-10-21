package com.founder.notificationservice.event.participant;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record ParticipantSideChangedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer participantId,
        Integer debateId,
        String firstName,
        String lastName,
        String userName,
        String profilePictureId,
        String previousSide,
        String side,
        String role,
        String status,
        String debateTitle
) {
}
