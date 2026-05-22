package com.founder.debateapp.websocket.publisher;

import com.founder.debateapp.websocket.dto.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class WsPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public void publish(String destination, String event, Integer debateId, Object data) {
        var envelope = new WsEnvelope(event, debateId, Instant.now(), data);
        messagingTemplate.convertAndSend(destination, envelope);
    }

    public void publishToUser(String userId, String event, Integer debateId, Object data) {
        var envelope = new WsEnvelope(event, debateId, Instant.now(), data);
        messagingTemplate.convertAndSendToUser(userId, "/queue/notifications", envelope);
    }
}
