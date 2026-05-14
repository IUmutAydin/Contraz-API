package com.founder.debateapp.unit.service;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxHelperTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OutboxHelper outboxHelper;

    @Test
    void saveOutbox_validPayload_shouldSerializeAndSave() throws Exception {
        var payload = new TestPayload("data");
        var json = "{\"value\":\"data\"}";
        when(objectMapper.writeValueAsString(payload)).thenReturn(json);

        outboxHelper.saveOutbox(AggregateType.DEBATE, "1", EventType.DEBATE_CREATED, payload);

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getAggregateType()).isEqualTo(AggregateType.DEBATE);
        assertThat(saved.getAggregateId()).isEqualTo("1");
        assertThat(saved.getEventType()).isEqualTo(EventType.DEBATE_CREATED);
        assertThat(saved.getPayload()).isEqualTo(json);
        assertThat(saved.isProcessed()).isFalse();
        verify(objectMapper).writeValueAsString(payload);
    }

    @Test
    void saveOutbox_serializationFails_shouldThrowIllegalState() throws Exception {
        var payload = new TestPayload("bad");
        when(objectMapper.writeValueAsString(payload)).thenThrow(new JsonProcessingException("boom") {});

        assertThatThrownBy(() ->
                outboxHelper.saveOutbox(AggregateType.VOTE, "2", EventType.VOTE_CAST, payload))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to serialize outbox payload");
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void publishAndSave_integerAggregateId_shouldDelegateToString() throws Exception {
        var payload = new TestPayload("data");
        var json = "{\"value\":\"data\"}";
        when(objectMapper.writeValueAsString(payload)).thenReturn(json);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, 42, EventType.PARTICIPANT_JOINED, payload);

        verify(outboxEventRepository).save(any());
        verify(eventPublisher).publishEvent(payload);
    }

    @Test
    void publishAndSave_stringAggregateId_shouldSaveAndPublish() throws Exception {
        var payload = new TestPayload("data");
        var json = "{\"value\":\"data\"}";
        when(objectMapper.writeValueAsString(payload)).thenReturn(json);

        outboxHelper.publishAndSave(AggregateType.CHAT, "abc", EventType.CHAT_MESSAGE_SENT, payload);

        verify(outboxEventRepository).save(any());
        verify(eventPublisher).publishEvent(payload);
    }

    @Test
    void markProcessed_foundUnprocessed_shouldSetProcessedAndSave() {
        var outbox = OutboxEvent.builder()
                .id(1L)
                .aggregateType(AggregateType.DEBATE)
                .aggregateId("1")
                .eventType(EventType.DEBATE_CREATED)
                .payload("{}")
                .processed(false)
                .build();
        when(outboxEventRepository.findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
                AggregateType.DEBATE, "1")).thenReturn(Optional.of(outbox));

        outboxHelper.markProcessed("1", AggregateType.DEBATE);

        assertThat(outbox.isProcessed()).isTrue();
        assertThat(outbox.getProcessedAt()).isNotNull();
        verify(outboxEventRepository).save(outbox);
    }

    @Test
    void markProcessed_noUnprocessedEvent_shouldDoNothing() {
        when(outboxEventRepository.findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
                AggregateType.DEBATE, "99")).thenReturn(Optional.empty());

        outboxHelper.markProcessed("99", AggregateType.DEBATE);

        verify(outboxEventRepository, never()).save(any());
    }

    private record TestPayload(String value) {}
}
