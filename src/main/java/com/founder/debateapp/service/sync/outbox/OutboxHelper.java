package com.founder.debateapp.service.sync.outbox;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public void saveOutbox(AggregateType aggregateType, String aggregateId,
                            EventType eventType, Object payloadObj) {
        try {
            var json = objectMapper.writeValueAsString(payloadObj);
            outboxEventRepository.save(OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload(json)
                    .processed(false)
                    .build());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    public void publishAndSave(AggregateType aggregateType, Integer aggregateId,
                               EventType eventType, Object payloadObj) {
        publishAndSave(aggregateType, String.valueOf(aggregateId), eventType, payloadObj);
    }

    public void publishAndSave(AggregateType aggregateType, String aggregateId,
                               EventType eventType, Object payloadObj) {
        saveOutbox(aggregateType, aggregateId, eventType, payloadObj);
        eventPublisher.publishEvent(payloadObj);
    }

    public void markProcessed(String aggregateId, AggregateType aggregateType) {
        outboxEventRepository.findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
                aggregateType, aggregateId
        ).ifPresent(outbox -> {
            outbox.setProcessed(true);
            outbox.setProcessedAt(Instant.now());
            outboxEventRepository.save(outbox);
        });
    }
}
