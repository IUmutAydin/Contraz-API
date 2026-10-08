package com.founder.debateservice.kafka.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.entity.outbox.OutboxEvent;
import com.founder.debateservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(String aggregateId, String aggregateType, EventType eventType, Object payloadObj) {
        try {
            outboxEventRepository.save(OutboxEvent.builder()
                    .aggregateId(aggregateId)
                    .aggregateType(aggregateType)
                    .payloadType(eventType.getEventClass().getName())
                    .payload(objectMapper.writeValueAsString(payloadObj))
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
