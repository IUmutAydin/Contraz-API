package com.founder.debateservice.websocket.publisher;

import com.founder.debateservice.websocket.dto.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class WsPublisher {

    private static final String TOPIC_DEBATE = "/topic/debate/%d";

    private final SimpMessagingTemplate messagingTemplate;

    public <T> void publishToDebate(Integer debateId, String event, T data) {
        var envelope = new WsEnvelope<T>(event, debateId, Instant.now(), data);
        messagingTemplate.convertAndSend(TOPIC_DEBATE.formatted(debateId), envelope);
    }

}
