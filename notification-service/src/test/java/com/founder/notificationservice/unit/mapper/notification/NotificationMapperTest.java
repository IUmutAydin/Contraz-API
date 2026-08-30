package com.founder.notificationservice.unit.mapper.notification;

import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.mapper.notification.NotificationMapper;
import com.founder.notificationservice.mapper.notification.NotificationMapperImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final NotificationMapper mapper = new NotificationMapperImpl();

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

}
