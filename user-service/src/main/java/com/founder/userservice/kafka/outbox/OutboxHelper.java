package com.founder.userservice.kafka.outbox;

import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.outbox.OutboxEvent;
import com.founder.userservice.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(Integer userId, EventType eventType, Object payloadObj) {
        try {
            outboxEventRepository.save(OutboxEvent.builder()
                    .userId(userId)
                    .eventType(eventType)
                    .payload(objectMapper.writeValueAsString(payloadObj))
                    .processed(false)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
