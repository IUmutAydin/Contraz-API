package com.founder.fileservice.kafka.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.entity.outbox.OutboxEvent;
import com.founder.fileservice.repository.outbox.OutboxEventRepository;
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
                    .aggregateId(String.valueOf(userId))
                    .aggregateType("profile-picture")
                    .payloadType(eventType.getEventClass().getName())
                    .payload(objectMapper.writeValueAsString(payloadObj))
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
