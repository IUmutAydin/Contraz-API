package com.founder.debateservice.unit.kafka.consumer.voice;

import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.kafka.consumer.voice.DebateVoiceConsumer;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.VoiceRoomSettings;
import com.founder.debateservice.service.livekit.VoiceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateVoiceConsumerTest {

    private static final String METADATA = "{\"debateId\":1,\"title\":\"Test\",\"visibility\":\"PUBLIC\"}";

    @Mock
    private LiveKitRoomService roomService;

    @Mock
    private VoiceService voiceService;

    @InjectMocks
    private DebateVoiceConsumer consumer;

    @Test
    void handleDebateStarted_createsRoomWithDebateSettings() {
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC",
                List.of("tag1"), 10, Instant.now(), "LIVE", Instant.now(), List.of());
        when(voiceService.findRoomSettings(1))
                .thenReturn(Optional.of(new VoiceRoomSettings(2, METADATA)));

        consumer.handleDebateStarted(event);

        verify(roomService).createRoom(1, 3, METADATA);
    }

    @Test
    void handleDebateStarted_debateMissing_skipsRoomCreation() {
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC",
                List.of("tag1"), 10, Instant.now(), "LIVE", Instant.now(), List.of());
        when(voiceService.findRoomSettings(1)).thenReturn(Optional.empty());

        consumer.handleDebateStarted(event);

        verifyNoInteractions(roomService);
    }

    @Test
    void handleDebateCompleted_callsCloseRoom() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(10));

        consumer.handleDebateCompleted(event);

        verify(roomService).closeRoom(1);
    }

    @Test
    void handleDebateCancelled_callsCloseRoom() {
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(10));

        consumer.handleDebateCancelled(event);

        verify(roomService).closeRoom(1);
    }

    @Test
    void handleDebateDepleted_callsCloseRoom() {
        var event = new DebateDepletedEvent(1, "DEPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(10));

        consumer.handleDebateDepleted(event);

        verify(roomService).closeRoom(1);
    }

    @Test
    void handleParticipantLeft_callsRemoveParticipant() {
        var event = new ParticipantLeftEvent(5, 1, 42, "Jane", "Doe", "janedoe", "picture-42",
                "OBSERVER", "PARTICIPANT", "LEFT");

        consumer.handleParticipantLeft(event);

        verify(roomService).removeParticipant(1, 42);
    }

    @Test
    void handleParticipantKicked_callsRemoveParticipant() {
        var event = new ParticipantKickedEvent(5, 1, 42, "John", "Doe", "johndoe",
                "picture-42", "FOR", "PARTICIPANT", "KICKED", "Test");

        consumer.handleParticipantKicked(event);

        verify(roomService).removeParticipant(1, 42);
    }

    @Test
    void handleUnknownEvent_doesNotCallRoomService() {
        var event = new Object();

        consumer.unknown(event);

        verifyNoInteractions(roomService, voiceService);
    }
}
