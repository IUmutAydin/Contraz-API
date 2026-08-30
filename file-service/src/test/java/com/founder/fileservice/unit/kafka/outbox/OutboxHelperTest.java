package com.founder.fileservice.unit.kafka.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.entity.outbox.OutboxEvent;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.outbox.OutboxEventRepository;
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

    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks private OutboxHelper outboxHelper;

    @Test
    void saveOutbox_validInput_savesOutboxEvent() throws Exception {
        var event = new ProfilePictureUploadedEvent(1, "http://cdn.example.com/pic.jpg", "1/uuid.jpg");
        when(objectMapper.writeValueAsString(event)).thenReturn("{\"userId\":1}");

        outboxHelper.saveOutbox("1", "profile-picture", EventType.PROFILE_PICTURE_UPLOADED, event);

        var captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getAggregateId()).isEqualTo("1");
        assertThat(saved.getAggregateType()).isEqualTo("profile-picture");
        assertThat(saved.getPayloadType()).isEqualTo(ProfilePictureUploadedEvent.class.getName());
        assertThat(saved.getPayload()).isEqualTo("{\"userId\":1}");
    }

    @Test
    void saveOutbox_serializationFails_throwsIllegalStateException() throws Exception {
        var event = new ProfilePictureUploadedEvent(1, "http://cdn.example.com/pic.jpg", "1/uuid.jpg");
        when(objectMapper.writeValueAsString(event)).thenThrow(new RuntimeException("serialization error"));

        assertThatThrownBy(() -> outboxHelper.saveOutbox(
                "1", "profile-picture", EventType.PROFILE_PICTURE_UPLOADED, event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("serialize");

        verify(outboxEventRepository, never()).save(any());
    }
}
