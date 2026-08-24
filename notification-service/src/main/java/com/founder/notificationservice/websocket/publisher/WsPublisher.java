package com.founder.notificationservice.websocket.publisher;

import com.founder.notificationservice.websocket.dto.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class WsPublisher {

    private static final String USER_NOTIFICATION_DESTINATION = "/queue/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public <T> void notifyUser(Integer userId, String event, T data) {
        var envelope = new WsEnvelope<T>(event, Instant.now(), data);
        messagingTemplate.convertAndSendToUser(
                String.valueOf(userId), USER_NOTIFICATION_DESTINATION, envelope);
    }
}
