package com.founder.userservice.kafka.outbox;

import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.outbox.OutboxEvent;
import com.founder.userservice.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.function.Function;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(Integer userId, EventType eventType, Object payloadObj) {
        saveOutbox(String.valueOf(userId), "user", eventType, ignored -> payloadObj);
    }

    public void saveOutbox(String aggregateId, String aggregateType, EventType eventType,
                           Function<UUID, Object> payloadFactory) {
        var eventId = UUID.randomUUID();
        try {
            outboxEventRepository.save(OutboxEvent.builder()
                    .id(eventId)
                    .aggregateId(aggregateId)
                    .aggregateType(aggregateType)
                    .payloadType(eventType.getEventClass().getName())
                    .payload(objectMapper.writeValueAsString(payloadFactory.apply(eventId)))
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }
}
