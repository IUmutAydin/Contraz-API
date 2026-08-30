package com.founder.notificationservice.event.club;

import com.founder.notificationservice.entity.notification.NotificationCategory;

import java.time.Instant;

public record ClubMemberModeratorAssignedNotificationEvent(
        Integer id,
        NotificationCategory category,
        Instant createdAt,
        Instant readAt,
        Integer membershipId,
        Integer clubId,
        Integer userId,
        String userFirstName,
        String userLastName,
        String userName,
        String profilePictureId,
        String role,
        String status,
        String clubTitle,
        Integer actorUserId
) {
}
