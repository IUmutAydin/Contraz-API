package com.founder.notificationservice.unit.mapper;

import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.mapper.NotificationMapper;
import com.founder.notificationservice.mapper.NotificationMapperImpl;
import com.founder.notificationservice.mapper.NotificationPayloadMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final NotificationMapper mapper = new NotificationMapperImpl(
            new NotificationPayloadMapper(objectMapper));

    @Test
    void toResponse_mapsPayloadAndNotificationState() {
        JsonNode payload = objectMapper.createObjectNode()
                .put("debateId", 42)
                .put("title", "Mapped Debate");
        var createdAt = Instant.parse("2026-08-23T12:00:00Z");
        var readAt = Instant.parse("2026-08-23T12:01:00Z");
        var notification = Notification.builder()
                .id(9)
                .category(NotificationCategory.DEBATE)
                .notificationType(NotificationType.DEBATE_STARTED)
                .sourceEventId(UUID.randomUUID())
                .actorUserId(7)
                .payload(payload)
                .readAt(readAt)
                .build();
        notification.setCreatedAt(createdAt);

        var response = mapper.toResponse(notification);

        assertThat(response.id()).isEqualTo(9);
        assertThat(response.category()).isEqualTo(NotificationCategory.DEBATE);
        assertThat(response.notificationType()).isEqualTo(NotificationType.DEBATE_STARTED);
        assertThat(response.actorUserId()).isEqualTo(7);
        assertThat(response.payload())
                .containsEntry("debateId", 42)
                .containsEntry("title", "Mapped Debate");
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.readAt()).isEqualTo(readAt);
    }

    @Test
    void toEntity_mapsNotificationMetadataAndJsonPayload() {
        var eventId = UUID.randomUUID();
        JsonNode payload = objectMapper.createObjectNode().put("targetUserId", 4);

        var notification = mapper.toEntity(
                4, NotificationType.USER_FOLLOWED, eventId, 3, payload);

        assertThat(notification.getId()).isNull();
        assertThat(notification.getRecipientUserId()).isEqualTo(4);
        assertThat(notification.getCategory()).isEqualTo(NotificationCategory.SOCIAL);
        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.USER_FOLLOWED);
        assertThat(notification.getSourceEventId()).isEqualTo(eventId);
        assertThat(notification.getActorUserId()).isEqualTo(3);
        assertThat(notification.getPayload()).isEqualTo(payload);
        assertThat(notification.getReadAt()).isNull();
    }

    @Test
    void toCreatedEvent_mapsFullNotificationWithoutTechnicalFields() {
        var notification = notification(9);
        notification.setActorUserId(7);
        notification.setPayload(objectMapper.createObjectNode().put("debateId", 42));
        notification.setCreatedAt(Instant.parse("2026-08-23T12:00:00Z"));

        NotificationCreatedEvent event = mapper.toCreatedEvent(notification);

        assertThat(event.id()).isEqualTo(9);
        assertThat(event.category()).isEqualTo(NotificationCategory.DEBATE);
        assertThat(event.notificationType()).isEqualTo(NotificationType.DEBATE_STARTED);
        assertThat(event.actorUserId()).isEqualTo(7);
        assertThat(event.payload()).containsEntry("debateId", 42);
        assertThat(event.createdAt()).isEqualTo(notification.getCreatedAt());
    }

    @Test
    void toPageResponse_withSentinel_shouldTrimExtraItemAndSetNextCursor() {
        var notifications = List.of(notification(3), notification(2), notification(1));

        var response = mapper.toPageResponse(notifications, 2);

        assertThat(response.items())
                .extracting(item -> item.id())
                .containsExactly(3, 2);
        assertThat(response.nextCursor()).isEqualTo(2);
        assertThat(response.hasMore()).isTrue();
    }

    @Test
    void toPageResponse_withoutSentinel_shouldReturnAllItemsWithoutCursor() {
        var notifications = List.of(notification(2), notification(1));

        var response = mapper.toPageResponse(notifications, 2);

        assertThat(response.items())
                .extracting(item -> item.id())
                .containsExactly(2, 1);
        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasMore()).isFalse();
    }

    private Notification notification(int id) {
        return Notification.builder()
                .id(id)
                .category(NotificationCategory.DEBATE)
                .notificationType(NotificationType.DEBATE_STARTED)
                .build();
    }
}
