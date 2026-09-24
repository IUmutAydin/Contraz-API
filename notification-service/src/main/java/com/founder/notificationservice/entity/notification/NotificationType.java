package com.founder.notificationservice.entity.notification;

public enum NotificationType {
    PARTICIPANT_INVITED(NotificationCategory.DEBATE),
    PARTICIPANT_ACCEPTED(NotificationCategory.DEBATE),
    PARTICIPANT_JOIN_REQUESTED(NotificationCategory.DEBATE),
    PARTICIPANT_DECLINED(NotificationCategory.DEBATE),
    PARTICIPANT_KICKED(NotificationCategory.DEBATE),
    PARTICIPANT_MODERATOR_ASSIGNED(NotificationCategory.DEBATE),
    PARTICIPANT_MODERATOR_REMOVED(NotificationCategory.DEBATE),
    PARTICIPANT_SIDE_CHANGED(NotificationCategory.DEBATE),
    DEBATE_STARTED(NotificationCategory.DEBATE),
    DEBATE_COMPLETED(NotificationCategory.DEBATE),
    DEBATE_CANCELLED(NotificationCategory.DEBATE),
    DEBATE_DEPLETED(NotificationCategory.DEBATE),
    CLUB_MEMBER_INVITED(NotificationCategory.CLUB),
    CLUB_MEMBER_ACCEPTED(NotificationCategory.CLUB),
    CLUB_MEMBER_JOIN_REQUESTED(NotificationCategory.CLUB),
    CLUB_MEMBER_DECLINED(NotificationCategory.CLUB),
    CLUB_MEMBER_KICKED(NotificationCategory.CLUB),
    CLUB_MEMBER_MODERATOR_ASSIGNED(NotificationCategory.CLUB),
    CLUB_MEMBER_MODERATOR_REMOVED(NotificationCategory.CLUB),
    USER_FOLLOWED(NotificationCategory.SOCIAL),
    MODERATION_WARNING(NotificationCategory.SECURITY),
    MODERATION_TEMP_BAN(NotificationCategory.SECURITY),
    MODERATION_PERMANENT_BAN(NotificationCategory.SECURITY);

    private final NotificationCategory category;

    NotificationType(NotificationCategory category) {
        this.category = category;
    }

    public NotificationCategory getCategory() {
        return category;
    }

}
