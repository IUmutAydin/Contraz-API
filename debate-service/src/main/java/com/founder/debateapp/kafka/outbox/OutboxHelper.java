package com.founder.debateapp.kafka.outbox;

import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(Integer debateId, EventType eventType, Object payloadObj) {
        try {
            outboxEventRepository.save(OutboxEvent.builder()
                    .aggregateId(String.valueOf(debateId))
                    .aggregateType("debate")
                    .payloadType(eventType.getEventClass().getName())
                    .payload(objectMapper.writeValueAsString(payloadObj))
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
