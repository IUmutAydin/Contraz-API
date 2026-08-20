package com.founder.userservice.unit.kafka.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.outbox.OutboxEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.repository.outbox.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxHelperTest {

    @Mock private OutboxEventRepository repository;

    @Test
    void saveOutbox_socialRelationUsesAggregateAndSameEventIdInPayload() throws Exception {
        var helper = new OutboxHelper(repository, new ObjectMapper().findAndRegisterModules());

        helper.saveOutbox("1:2", "social_relation", EventType.USER_FOLLOWED,
                eventId -> new com.founder.userservice.kafka.event.UserFollowedEvent(
                        eventId, 1, 2, Instant.parse("2026-08-19T00:00:00Z")));

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getAggregateId()).isEqualTo("1:2");
        assertThat(saved.getAggregateType()).isEqualTo("social_relation");
        assertThat(saved.getId()).isNotNull();
        assertThat(new ObjectMapper().readTree(saved.getPayload()).get("eventId").asText())
                .isEqualTo(saved.getId().toString());
    }
}
