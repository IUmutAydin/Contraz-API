package com.founder.notificationservice.unit.websocket;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.websocket.dto.WsEnvelope;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WsPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Test
    void notifyUser_shouldSendFullNotificationEnvelopeToUserQueue() {
        var publisher = new WsPublisher(messagingTemplate);
        var event = new NotificationCreatedEvent(
                10, NotificationCategory.DEBATE, NotificationType.DEBATE_STARTED,
                null, Map.of("debateId", 42), Instant.parse("2026-08-24T12:00:00Z"), null);

        publisher.notifyUser(7, "NOTIFICATION_CREATED", event);

        var captor = ArgumentCaptor.forClass(WsEnvelope.class);
        verify(messagingTemplate).convertAndSendToUser(eq("7"), eq("/queue/notifications"), captor.capture());
        assertThat(captor.getValue().event()).isEqualTo("NOTIFICATION_CREATED");
        assertThat(captor.getValue().data()).isEqualTo(event);
        assertThat(captor.getValue().timestamp()).isNotNull();
    }
}
