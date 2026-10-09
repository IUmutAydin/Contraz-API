package com.founder.userservice.kafka.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.outbox.OutboxEvent;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxHelper {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void saveOutbox(String aggregateId, String aggregateType, EventType eventType,
                           Object payloadObj) {
        var eventId = UUID.randomUUID();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(payloadObj);
        } catch (JsonProcessingException exception) {
            log.error("Failed to serialize outbox payload for aggregateType={}", aggregateType, exception);
            throw new UserException(BusinessErrorCodes.OUTBOX_PAYLOAD_SERIALIZATION_FAILED, exception);
        }

        outboxEventRepository.save(OutboxEvent.builder()
                .id(eventId)
                .aggregateId(aggregateId)
                .aggregateType(aggregateType)
                .payloadType(eventType.getEventClass().getName())
                .payload(payload)
                .build());
    }
}
