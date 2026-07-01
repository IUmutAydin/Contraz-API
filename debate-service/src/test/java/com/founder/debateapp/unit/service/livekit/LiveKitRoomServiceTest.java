package com.founder.debateapp.unit.service.livekit;

import com.founder.debateapp.properties.LiveKitProperties;
import com.founder.debateapp.service.livekit.LiveKitCallHelper;
import com.founder.debateapp.service.livekit.LiveKitRoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LiveKitRoomServiceTest {

    @Mock
    private LiveKitCallHelper callHelper;

    private LiveKitProperties properties;
    private LiveKitRoomService roomService;

    @BeforeEach
    void setUp() {
        properties = new LiveKitProperties();
        properties.setUrl("https://livekit.example.com");
        properties.setApiKey("api-key");
        properties.setApiSecret("api-secret");
        properties.setRoomPrefix("debate:");
        properties.setTokenTtlHours(4);
        roomService = new LiveKitRoomService(properties, callHelper);
    }

    @Test
    void createRoom_callsHelperWithCorrectRoomName() {
        roomService.createRoom(1);

        verify(callHelper).createRoom("debate:1");
    }

    @Test
    void closeRoom_callsHelperWithCorrectRoomName() {
        roomService.closeRoom(1);

        verify(callHelper).deleteRoom("debate:1");
    }

    @Test
    void grantMic_callsUpdateMicPermissionWithTrue() {
        roomService.grantMic(1, 42);

        verify(callHelper).updateMicPermission("debate:1", "42", true);
    }

    @Test
    void revokeMic_callsUpdateMicPermissionWithFalse() {
        roomService.revokeMic(1, 42);

        verify(callHelper).updateMicPermission("debate:1", "42", false);
    }

    @Test
    void updateMicMetadata_formatsJsonCorrectly() {
        roomService.updateMicMetadata(1, 42, "granted", 99);

        verify(callHelper).updateParticipantMetadata("debate:1", "42", "{\"mic\":\"granted\",\"by\":99}");
    }

    @Test
    void updateRaiseHandMetadata_formatsJsonCorrectly() {
        roomService.updateRaiseHandMetadata(1, 42, true);

        verify(callHelper).updateParticipantMetadata("debate:1", "42", "{\"handRaised\":true}");
    }

    @Test
    void updateRaiseHandMetadata_false_formatsJsonCorrectly() {
        roomService.updateRaiseHandMetadata(1, 42, false);

        verify(callHelper).updateParticipantMetadata("debate:1", "42", "{\"handRaised\":false}");
    }

    @Test
    void muteAll_callsMuteForAllUsers() {
        roomService.muteAll(1, List.of(10, 20, 30));

        verify(callHelper).mutePublishedTracks("debate:1", "10", true);
        verify(callHelper).mutePublishedTracks("debate:1", "20", true);
        verify(callHelper).mutePublishedTracks("debate:1", "30", true);
    }

    @Test
    void muteAll_emptyList_doesNothing() {
        roomService.muteAll(1, List.of());

        verify(callHelper, never()).mutePublishedTracks(anyString(), anyString(), anyBoolean());
    }
}
