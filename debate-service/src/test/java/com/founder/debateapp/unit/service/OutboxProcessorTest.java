package com.founder.debateapp.unit.service;

import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.event.DebateCreatedEvent;
import com.founder.debateapp.kafka.outbox.OutboxProcessor;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxProcessorTest {

    @Mock
    private OutboxEventRepository outboxRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxProcessor outboxProcessor;

    @Test
    void processPendingEvents_pendingEventsExist_shouldDeserializeAndPublish() throws Exception {
        var event = OutboxEvent.builder()
                .id(1L)
                .debateId(1)
                .eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":1}")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        var appEvent = new DebateCreatedEvent(1, "Title", "desc", 10, "John", "Doe", "johndoe",
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        doReturn(appEvent).when(objectMapper).readValue(event.getPayload(), EventType.DEBATE_CREATED.getEventClass());
        when(kafkaTemplate.send(eq("debate.events"), eq("1"), any())).thenReturn(
                CompletableFuture.completedFuture(mock(SendResult.class)));

        outboxProcessor.processPendingEvents();

        verify(kafkaTemplate).send("debate.events", "1", appEvent);
        verify(outboxRepository).save(argThat(e -> e.isProcessed() && e.getProcessedAt() != null));
    }

    @Test
    void processPendingEvents_deserializationFails_shouldMarkProcessed() throws Exception {
        var event = OutboxEvent.builder()
                .id(2L)
                .debateId(2)
                .eventType(EventType.DEBATE_CREATED)
                .payload("invalid json")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        when(objectMapper.readValue(event.getPayload(), EventType.DEBATE_CREATED.getEventClass()))
                .thenThrow(new RuntimeException("Deserialization failed"));

        outboxProcessor.processPendingEvents();

        verify(kafkaTemplate, never()).send(any(String.class), any(String.class), any());
        verify(outboxRepository).save(argThat(OutboxEvent::isProcessed));
    }

    @Test
    void processPendingEvents_kafkaPublishFails_shouldNotMarkProcessed() throws Exception {
        var event = OutboxEvent.builder()
                .id(3L)
                .debateId(3)
                .eventType(EventType.DEBATE_STARTED)
                .payload("{}")
                .processed(false)
                .build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event));
        var appEvent = new com.founder.debateapp.event.DebateStartedEvent(3, "LIVE", java.time.Instant.now());
        doReturn(appEvent).when(objectMapper).readValue(event.getPayload(), EventType.DEBATE_STARTED.getEventClass());
        var failedFuture = new CompletableFuture<SendResult<String, Object>>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka down"));
        when(kafkaTemplate.send(eq("debate.events"), eq("3"), any())).thenReturn(failedFuture);

        outboxProcessor.processPendingEvents();

        verify(outboxRepository, never()).save(argThat(OutboxEvent::isProcessed));
    }

    @Test
    void processPendingEvents_emptyPending_shouldDoNothing() {
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        outboxProcessor.processPendingEvents();

        verify(kafkaTemplate, never()).send(any(String.class), any(String.class), any());
    }

    @Test
    void processPendingEvents_multipleEvents_shouldPublishAllInOrder() throws Exception {
        var event1 = OutboxEvent.builder()
                .id(1L).debateId(1).eventType(EventType.DEBATE_CREATED)
                .payload("{\"debateId\":1}").processed(false).build();
        var event2 = OutboxEvent.builder()
                .id(2L).debateId(1).eventType(EventType.DEBATE_STARTED)
                .payload("{\"debateId\":1}").processed(false).build();
        when(outboxRepository.findAllByProcessedFalseOrderByCreatedAtAsc(any(Pageable.class)))
                .thenReturn(List.of(event1, event2));
        var created = new DebateCreatedEvent(1, "Title", "desc", 10, "John", "Doe", "johndoe",
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        var started = new com.founder.debateapp.event.DebateStartedEvent(1, "LIVE", java.time.Instant.now());
        doReturn(created).when(objectMapper).readValue(eq(event1.getPayload()), eq(EventType.DEBATE_CREATED.getEventClass()));
        doReturn(started).when(objectMapper).readValue(eq(event2.getPayload()), eq(EventType.DEBATE_STARTED.getEventClass()));
        when(kafkaTemplate.send(any(String.class), any(String.class), any())).thenReturn(
                CompletableFuture.completedFuture(mock(SendResult.class)));

        outboxProcessor.processPendingEvents();

        var inOrder = inOrder(kafkaTemplate);
        inOrder.verify(kafkaTemplate).send("debate.events", "1", created);
        inOrder.verify(kafkaTemplate).send("debate.events", "1", started);
        verify(outboxRepository, times(2)).save(argThat(OutboxEvent::isProcessed));
    }
}
