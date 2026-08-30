package com.founder.notificationservice.unit.websocket;

import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.websocket.dto.WsEnvelope;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WsPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Test
    void notifyUser_shouldSendSpecificNotificationEnvelopeToUserQueue() {
        var publisher = new WsPublisher(messagingTemplate);
        var event = new DebateStartedNotificationEvent(
                10, NotificationCategory.DEBATE,
                Instant.parse("2026-08-24T12:00:00Z"), null,
                42, "Debate", "ONE_VS_ONE", "PUBLIC", List.of("tag"),
                7, Instant.parse("2026-08-24T11:00:00Z"), "LIVE", Instant.now());

        publisher.notifyUser(7, "DEBATE_STARTED", event);

        var captor = ArgumentCaptor.forClass(WsEnvelope.class);
        verify(messagingTemplate).convertAndSendToUser(eq("7"), eq("/queue/notifications"), captor.capture());
        assertThat(captor.getValue().event()).isEqualTo("DEBATE_STARTED");
        assertThat(captor.getValue().data()).isEqualTo(event);
        assertThat(captor.getValue().timestamp()).isNotNull();
    }
}
