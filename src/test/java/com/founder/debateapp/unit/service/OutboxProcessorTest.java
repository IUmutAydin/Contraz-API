package com.founder.debateapp.unit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.DebateCreatedEvent;
import com.founder.debateapp.service.sync.outbox.OutboxProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxProcessorTest {

    @Mock
    private OutboxEventRepository outboxRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private OutboxProcessor outboxProcessor;

    @Test
    void processPendingEvents_noPending_shouldDoNothing() {
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        outboxProcessor.processPendingEvents();

        verifyNoInteractions(eventPublisher, objectMapper, transactionTemplate);
    }

    @Test
    void processPendingEvents_withPending_shouldProcess() throws Exception {
        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("5")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":5,\"title\":\"Test\"}")
                .processed(false)
                .build();

        DebateCreatedEvent deserialized = new DebateCreatedEvent(
                5, "Test", null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null
        );

        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        doAnswer(inv -> {
            Consumer<TransactionStatus> consumer = inv.getArgument(0);
            consumer.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        when(objectMapper.readValue(eq(event.getPayload()), eq(DebateCreatedEvent.class)))
                .thenReturn(deserialized);
        when(outboxRepository.findById(1L)).thenReturn(Optional.of(event));

        outboxProcessor.processPendingEvents();

        verify(eventPublisher).publishEvent(deserialized);
    }

    @Test
    void processPendingEvents_deserializationFails_shouldContinue() throws Exception {
        OutboxEvent event1 = OutboxEvent.builder()
                .id(1L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("5")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{invalid}")
                .processed(false)
                .build();

        OutboxEvent event2 = OutboxEvent.builder()
                .id(2L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("6")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":6,\"title\":\"Second\"}")
                .processed(false)
                .build();

        DebateCreatedEvent deserialized2 = new DebateCreatedEvent(
                6, "Second", null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null
        );

        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event1, event2));
        doAnswer(inv -> {
            Consumer<TransactionStatus> consumer = inv.getArgument(0);
            consumer.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        when(objectMapper.readValue(eq(event1.getPayload()), eq(DebateCreatedEvent.class)))
                .thenThrow(new RuntimeException("parse error"));
        when(objectMapper.readValue(eq(event2.getPayload()), eq(DebateCreatedEvent.class)))
                .thenReturn(deserialized2);
        when(outboxRepository.findById(2L)).thenReturn(Optional.of(event2));

        outboxProcessor.processPendingEvents();

        verify(eventPublisher).publishEvent(deserialized2);
    }
}
