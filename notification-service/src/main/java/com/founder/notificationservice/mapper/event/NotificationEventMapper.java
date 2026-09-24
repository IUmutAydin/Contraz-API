package com.founder.notificationservice.mapper.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.event.debate.DebateCancelledNotificationEvent;
import com.founder.notificationservice.event.debate.DebateCompletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateDepletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberAcceptedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberDeclinedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberInvitedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberKickedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantAcceptedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantDeclinedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantKickedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.social.UserFollowedNotificationEvent;
import com.founder.notificationservice.event.moderation.ModerationNotificationEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class NotificationEventMapper {

    private final ObjectMapper objectMapper;

    public NotificationEventMapping toEvent(Notification notification) {
        var payload = createPayload(notification);
        return switch (notification.getNotificationType()) {
            case DEBATE_STARTED -> map(notification, EventType.DEBATE_STARTED,
                    payload, DebateStartedNotificationEvent.class);
            case DEBATE_COMPLETED -> map(notification, EventType.DEBATE_COMPLETED,
                    payload, DebateCompletedNotificationEvent.class);
            case DEBATE_CANCELLED -> map(notification, EventType.DEBATE_CANCELLED,
                    payload, DebateCancelledNotificationEvent.class);
            case DEBATE_DEPLETED -> map(notification, EventType.DEBATE_DEPLETED,
                    payload, DebateDepletedNotificationEvent.class);
            case CLUB_MEMBER_INVITED -> map(notification, EventType.CLUB_MEMBER_INVITED,
                    payload, ClubMemberInvitedNotificationEvent.class);
            case CLUB_MEMBER_ACCEPTED -> map(notification, EventType.CLUB_MEMBER_ACCEPTED,
                    payload, ClubMemberAcceptedNotificationEvent.class);
            case CLUB_MEMBER_JOIN_REQUESTED -> map(notification, EventType.CLUB_MEMBER_JOIN_REQUESTED,
                    payload, ClubMemberJoinRequestedNotificationEvent.class);
            case CLUB_MEMBER_DECLINED -> map(notification, EventType.CLUB_MEMBER_DECLINED,
                    payload, ClubMemberDeclinedNotificationEvent.class);
            case CLUB_MEMBER_KICKED -> map(notification, EventType.CLUB_MEMBER_KICKED,
                    payload, ClubMemberKickedNotificationEvent.class);
            case CLUB_MEMBER_MODERATOR_ASSIGNED -> map(notification, EventType.CLUB_MEMBER_MODERATOR_ASSIGNED,
                    payload, ClubMemberModeratorAssignedNotificationEvent.class);
            case CLUB_MEMBER_MODERATOR_REMOVED -> map(notification, EventType.CLUB_MEMBER_MODERATOR_REMOVED,
                    payload, ClubMemberModeratorRemovedNotificationEvent.class);
            case PARTICIPANT_INVITED -> map(notification, EventType.PARTICIPANT_INVITED,
                    payload, ParticipantInvitedNotificationEvent.class);
            case PARTICIPANT_ACCEPTED -> map(notification, EventType.PARTICIPANT_ACCEPTED,
                    payload, ParticipantAcceptedNotificationEvent.class);
            case PARTICIPANT_JOIN_REQUESTED -> map(notification, EventType.PARTICIPANT_JOIN_REQUESTED,
                    payload, ParticipantJoinRequestedNotificationEvent.class);
            case PARTICIPANT_DECLINED -> map(notification, EventType.PARTICIPANT_DECLINED,
                    payload, ParticipantDeclinedNotificationEvent.class);
            case PARTICIPANT_KICKED -> map(notification, EventType.PARTICIPANT_KICKED,
                    payload, ParticipantKickedNotificationEvent.class);
            case PARTICIPANT_MODERATOR_ASSIGNED -> map(notification, EventType.PARTICIPANT_MODERATOR_ASSIGNED,
                    payload, ParticipantModeratorAssignedNotificationEvent.class);
            case PARTICIPANT_MODERATOR_REMOVED -> map(notification, EventType.PARTICIPANT_MODERATOR_REMOVED,
                    payload, ParticipantModeratorRemovedNotificationEvent.class);
            case PARTICIPANT_SIDE_CHANGED -> map(notification, EventType.PARTICIPANT_SIDE_CHANGED,
                    payload, ParticipantSideChangedNotificationEvent.class);
            case USER_FOLLOWED -> map(notification, EventType.USER_FOLLOWED,
                    payload, UserFollowedNotificationEvent.class);
            case MODERATION_WARNING, MODERATION_TEMP_BAN, MODERATION_PERMANENT_BAN ->
                    map(notification, EventType.MODERATION_NOTIFICATION,
                    payload, ModerationNotificationEvent.class);
        };
    }

    public List<NotificationEventMapping> toEvents(List<Notification> notifications) {
        return notifications.stream().map(this::toEvent).toList();
    }

    private ObjectNode createPayload(Notification notification) {
        var payload = notification.getPayload();
        var node = payload != null && payload.isObject()
                ? (ObjectNode) payload.deepCopy()
                : objectMapper.createObjectNode();

        node.remove(List.of("recipientUserIds", "targetUserId", "sourceUserId"));
        if (notification.getNotificationType() != NotificationType.PARTICIPANT_JOIN_REQUESTED
                && notification.getNotificationType() != NotificationType.PARTICIPANT_DECLINED
                && notification.getCategory() != NotificationCategory.CLUB) {
            node.remove("userId");
        }
        if (notification.getNotificationType() == NotificationType.DEBATE_STARTED
                && node.has("createdAt")) {
            node.set("debateCreatedAt", node.get("createdAt").deepCopy());
            node.remove("createdAt");
        }
        set(node, "id", notification.getId());
        set(node, "category", notification.getCategory());
        if (notification.getNotificationType() == NotificationType.USER_FOLLOWED) {
            set(node, "actorUserId", notification.getActorUserId());
        }
        if (notification.getCategory() == NotificationCategory.SECURITY) {
            node.remove(List.of("actionId", "reportId", "targetUserId", "occurredAt", "targetType", "targetId"));
            set(node, "notificationType", notification.getNotificationType());
        }
        set(node, "createdAt", notification.getCreatedAt());
        set(node, "readAt", notification.getReadAt());
        return node;
    }

    private <T> NotificationEventMapping map(
            Notification notification, EventType type, JsonNode payload, Class<T> eventClass) {
        try {
            return new NotificationEventMapping(
                    type,
                    notification.getId(),
                    notification.getCreatedAt(),
                    objectMapper.treeToValue(payload, eventClass));
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to map notification event", exception);
        }
    }

    private void set(ObjectNode node, String field, Object value) {
        node.set(field, objectMapper.valueToTree(value));
    }
}
