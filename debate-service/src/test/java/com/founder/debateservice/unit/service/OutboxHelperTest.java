package com.founder.debateservice.unit.service;

import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.entity.outbox.OutboxEvent;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.repository.outbox.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @InjectMocks
    private OutboxHelper outboxHelper;

    @Test
    void saveOutbox_validPayload_shouldSerializeAndSave() throws Exception {
        var payload = new TestPayload("data");
        var json = "{\"value\":\"data\"}";
        when(objectMapper.writeValueAsString(payload)).thenReturn(json);

        outboxHelper.saveOutbox("1", "debate", EventType.DEBATE_CREATED, payload);

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getAggregateId()).isEqualTo("1");
        assertThat(saved.getAggregateType()).isEqualTo("debate");
        assertThat(saved.getPayloadType()).isEqualTo(EventType.DEBATE_CREATED.getEventClass().getName());
        assertThat(saved.getPayload()).isEqualTo(json);
    }

    @Test
    void saveOutbox_serializationFails_shouldThrowIllegalState() throws Exception {
        var payload = new TestPayload("bad");
        when(objectMapper.writeValueAsString(payload)).thenThrow(new JsonProcessingException("boom") {});

        assertThatThrownBy(() ->
                outboxHelper.saveOutbox("2", "debate", EventType.VOTE_CAST, payload))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to serialize outbox payload");
        verify(outboxEventRepository, never()).save(any());
    }

    private record TestPayload(String value) {}
}
