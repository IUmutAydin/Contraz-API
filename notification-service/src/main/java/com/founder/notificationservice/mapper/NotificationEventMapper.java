package com.founder.notificationservice.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.event.DebateCancelledNotificationEvent;
import com.founder.notificationservice.event.DebateCompletedNotificationEvent;
import com.founder.notificationservice.event.DebateDepletedNotificationEvent;
import com.founder.notificationservice.event.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.ParticipantAcceptedNotificationEvent;
import com.founder.notificationservice.event.ParticipantDeclinedNotificationEvent;
import com.founder.notificationservice.event.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.ParticipantJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.ParticipantKickedNotificationEvent;
import com.founder.notificationservice.event.ParticipantModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.ParticipantModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.UserFollowedNotificationEvent;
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
                && notification.getNotificationType() != NotificationType.PARTICIPANT_DECLINED) {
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
