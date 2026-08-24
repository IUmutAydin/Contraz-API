package com.founder.notificationservice.unit.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.entity.outbox.OutboxEvent;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.kafka.outbox.OutboxHelper;
import com.founder.notificationservice.repository.outbox.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxHelperTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxHelper outboxHelper;

    @BeforeEach
    void setUp() {
        outboxHelper = new OutboxHelper(outboxEventRepository, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void saveOutbox_notificationEvent_shouldPersistRecipientKeyAndSerializedPayload() throws Exception {
        var event = new NotificationCreatedEvent(
                12,
                NotificationCategory.SOCIAL,
                NotificationType.USER_FOLLOWED,
                3,
                Map.of("sourceUserName", "source-user"),
                Instant.parse("2026-08-24T12:00:00Z"),
                null);

        outboxHelper.saveOutbox(4, EventType.NOTIFICATION_CREATED, event);

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        var outboxEvent = captor.getValue();

        assertThat(outboxEvent.getId()).isNotNull();
        assertThat(outboxEvent.getAggregateId()).isEqualTo("4");
        assertThat(outboxEvent.getAggregateType()).isEqualTo("notification");
        assertThat(outboxEvent.getPayloadType()).isEqualTo(NotificationCreatedEvent.class.getName());
        var payload = new ObjectMapper().readTree(outboxEvent.getPayload());
        assertThat(payload.get("id").asInt()).isEqualTo(12);
        assertThat(payload.get("actorUserId").asInt()).isEqualTo(3);
    }
}
