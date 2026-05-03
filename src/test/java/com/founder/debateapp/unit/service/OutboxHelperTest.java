package com.founder.debateapp.unit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.VoteCastEvent;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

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
    void saveOutbox_shouldSerializeAndSave() throws Exception {
        var payload = new VoteCastEvent(1, 5, 10, "FOR", null);
        var json = "{\"voteId\":1,\"debateId\":5,\"voterId\":10,\"side\":\"FOR\",\"previousSide\":null}";

        when(objectMapper.writeValueAsString(payload)).thenReturn(json);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        outboxHelper.saveOutbox(AggregateType.VOTE, "1", EventType.VOTE_CAST, payload);

        verify(objectMapper).writeValueAsString(payload);

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());

        var event = captor.getValue();
        assertThat(event.getAggregateType()).isEqualTo(AggregateType.VOTE);
        assertThat(event.getAggregateId()).isEqualTo("1");
        assertThat(event.getEventType()).isEqualTo(EventType.VOTE_CAST);
        assertThat(event.getPayload()).isEqualTo(json);
        assertThat(event.isProcessed()).isFalse();
    }

    @Test
    void saveOutbox_serializationFailed_shouldThrow() throws Exception {
        var payload = new VoteCastEvent(1, 5, 10, "FOR", null);

        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("test") {});

        assertThatThrownBy(() -> outboxHelper.saveOutbox(AggregateType.VOTE, "1", EventType.VOTE_CAST, payload))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Failed to serialize outbox payload")
                .hasCauseInstanceOf(JsonProcessingException.class);

        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void publishAndSave_withIntegerId_shouldSaveAndPublish() throws Exception {
        var payload = new VoteCastEvent(1, 5, 10, "FOR", null);
        var json = "{\"voteId\":1}";

        when(objectMapper.writeValueAsString(payload)).thenReturn(json);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        outboxHelper.publishAndSave(AggregateType.VOTE, 1, EventType.VOTE_CAST, payload);

        verify(outboxEventRepository).save(any(OutboxEvent.class));
        verify(eventPublisher).publishEvent(payload);
    }

    @Test
    void publishAndSave_withStringId_shouldSaveAndPublish() throws Exception {
        var payload = new VoteCastEvent(2, 3, 7, "AGAINST", null);
        var json = "{\"voteId\":2}";

        when(objectMapper.writeValueAsString(payload)).thenReturn(json);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        outboxHelper.publishAndSave(AggregateType.VOTE, "42", EventType.VOTE_CAST, payload);

        verify(outboxEventRepository).save(any(OutboxEvent.class));
        verify(eventPublisher).publishEvent(payload);
    }
}
