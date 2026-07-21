package com.founder.debateapp.websocket.publisher;

import com.founder.debateapp.websocket.dto.WsEnvelope;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class WsPublisher {

    private static final String TOPIC_DEBATE = "/topic/debate/%d";

    private final SimpMessagingTemplate messagingTemplate;

    public <T> void publishToDebate(Integer debateId, String event, T data) {
        var envelope = new WsEnvelope<T>(event, debateId, Instant.now(), data);
        messagingTemplate.convertAndSend(TOPIC_DEBATE.formatted(debateId), envelope);
    }

    public <T> void notifyUser(Integer userId, String event, Integer debateId, T data) {
        var envelope = new WsEnvelope<T>(event, debateId, Instant.now(), data);
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", envelope);
    }

    public <T> void notifyUsers(List<Integer> userIds, String event, Integer debateId, T data) {
        var envelope = new WsEnvelope<T>(event, debateId, Instant.now(), data);
        for (var userId : userIds) {
            messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", envelope);
        }
    }
}
