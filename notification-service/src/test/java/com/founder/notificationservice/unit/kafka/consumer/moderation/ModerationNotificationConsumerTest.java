package com.founder.notificationservice.unit.kafka.consumer.moderation;

import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.consumer.moderation.ModerationNotificationConsumer;
import com.founder.notificationservice.kafka.inbound.moderation.ModerationUserActionAppliedEvent;
import com.founder.notificationservice.service.notification.NotificationEventSyncService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

class ModerationNotificationConsumerTest {

    @Mock
    private NotificationEventSyncService notificationEventSyncService;

    private ModerationNotificationConsumer consumer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        consumer = new ModerationNotificationConsumer(notificationEventSyncService);
    }

    @Test
    void handleUserAction_createsWarningNotificationForTargetUser() {
        var event = new ModerationUserActionAppliedEvent(
                10, 20, "WARNING", "PROFILE", "7", 7, null, Instant.now());
        var record = record();

        consumer.handleUserAction(event, record);

        verify(notificationEventSyncService).save(
                eq(event), eq(record), eq(NotificationType.MODERATION_WARNING), eq(7));
    }

    private ConsumerRecord<String, String> record() {
        return new ConsumerRecord<>("moderation.events", 0, 0L, "7", "payload");
    }
}
