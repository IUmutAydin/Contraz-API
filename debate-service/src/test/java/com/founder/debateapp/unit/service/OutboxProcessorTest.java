package com.founder.debateapp.unit.service;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.event.sync.DebateCreatedEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.outbox.OutboxProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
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

    private void mockTransactionExecution() {
        doAnswer(inv -> {
            Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    void processPendingEvents_pendingEventsExist_shouldDeserializeAndPublish() throws Exception {
        mockTransactionExecution();
        var event = OutboxEvent.builder()
                .id(1L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("1")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":1}")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));
        var appEvent = new DebateCreatedEvent(1, "Title", "slug", "desc", "topic",
                10, "John", "Doe", "johndoe", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 10, null, 60, null, null, List.of());
        doReturn(appEvent).when(objectMapper).readValue(event.getPayload(), EventType.DEBATE_CREATED.getEventClass());
        when(outboxRepository.findById(1L)).thenReturn(Optional.of(event));

        outboxProcessor.processPendingEvents();

        verify(eventPublisher).publishEvent(appEvent);
    }

    @Test
    void processPendingEvents_deserializationFails_shouldSkipEvent() throws Exception {
        mockTransactionExecution();
        var event = OutboxEvent.builder()
                .id(2L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("2")
                .eventType(EventType.DEBATE_CREATED)
                .payload("invalid json")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));
        when(objectMapper.readValue(event.getPayload(), EventType.DEBATE_CREATED.getEventClass()))
                .thenThrow(new RuntimeException("Deserialization failed"));

        outboxProcessor.processPendingEvents();

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void processPendingEvents_nullEventClass_shouldSkipEvent() {
        mockTransactionExecution();
        EventType nullClassType = mock(EventType.class);
        when(nullClassType.getEventClass()).thenReturn(null);
        var event = OutboxEvent.builder()
                .id(3L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("3")
                .eventType(nullClassType)
                .payload("{}")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));

        outboxProcessor.processPendingEvents();

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void processPendingEvents_alreadyProcessedOnReload_shouldSkipEvent() throws Exception {
        mockTransactionExecution();
        var event = OutboxEvent.builder()
                .id(4L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("4")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":4}")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));
        var appEvent = new DebateCreatedEvent(4, "Title", "slug", "desc", "topic",
                10, "John", "Doe", "johndoe", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 10, null, 60, null, null, List.of());
        doReturn(appEvent).when(objectMapper).readValue(event.getPayload(), EventType.DEBATE_CREATED.getEventClass());
        when(outboxRepository.findById(4L)).thenReturn(Optional.empty());

        outboxProcessor.processPendingEvents();

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void processPendingEvents_emptyPending_shouldDoNothing() {
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any()))
                .thenReturn(Collections.emptyList());

        outboxProcessor.processPendingEvents();

        verify(transactionTemplate, never()).executeWithoutResult(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
