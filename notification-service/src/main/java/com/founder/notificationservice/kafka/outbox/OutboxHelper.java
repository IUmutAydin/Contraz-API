package com.founder.notificationservice.kafka.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.outbox.EventType;
import com.founder.notificationservice.entity.outbox.OutboxEvent;
import com.founder.notificationservice.event.NotificationCreatedEvent;
import com.founder.notificationservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(Integer recipientUserId,
                           EventType eventType,
                           NotificationCreatedEvent event) {
        try {
            outboxEventRepository.save(OutboxEvent.builder()
                    .id(UUID.randomUUID())
                    .aggregateId(String.valueOf(recipientUserId))
                    .aggregateType("notification")
                    .payloadType(eventType.getEventClass().getName())
                    .payload(objectMapper.writeValueAsString(event))
                    .build());
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to serialize outbox payload", exception);
        }
    }
}
