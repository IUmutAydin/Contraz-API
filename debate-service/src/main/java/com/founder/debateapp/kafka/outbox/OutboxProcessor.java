package com.founder.debateapp.kafka.outbox;

import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxProcessor {

    private static final String TOPIC = "debate.events";

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 2000, initialDelay = 1000)
    public void processPendingEvents() {
        var pending = outboxRepository
                .findAllByProcessedFalseOrderByCreatedAtAsc(PageRequest.of(0, 100));

        for (var event : pending) {
            var deserialized = deserialize(event);
            if (deserialized == null) {
                markProcessed(event);
                continue;
            }
            try {
                kafkaTemplate.send(TOPIC, String.valueOf(event.getDebateId()), deserialized).get();
                markProcessed(event);
                log.info("Published outbox event id={}, debateId={}, type={}", event.getId(), event.getDebateId(), event.getEventType());
            } catch (Exception e) {
                log.error("Kafka publish failed for outbox id={}, type={}", event.getId(), event.getEventType(), e);
            }
        }
    }

    private void markProcessed(OutboxEvent event) {
        event.setProcessed(true);
        event.setProcessedAt(Instant.now());
        outboxRepository.save(event);
    }

    private Object deserialize(OutboxEvent event) {
        var eventClass = event.getEventType().getEventClass();
        try {
            return objectMapper.readValue(event.getPayload(), eventClass);
        } catch (Exception e) {
            log.error("Failed to deserialize outbox event id={}, type={}", event.getId(), event.getEventType(), e);
            return null;
        }
    }
}
