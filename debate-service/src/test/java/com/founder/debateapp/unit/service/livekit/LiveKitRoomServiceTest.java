package com.founder.debateapp.unit.service.livekit;

import com.founder.debateapp.exception.error.debate.LiveKitApiException;
import com.founder.debateapp.properties.LiveKitProperties;
import com.founder.debateapp.service.livekit.LiveKitRoomService;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import retrofit2.Call;
import retrofit2.Response;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LiveKitRoomServiceTest {

    @Mock
    private RoomServiceClient roomServiceClient;

    private LiveKitRoomService roomService;

    @BeforeEach
    void setUp() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setRoomPrefix("debate:");
        roomService = new LiveKitRoomService(properties, roomServiceClient);
    }

    @Test
    void createRoom_callsClientWithPrefixedName() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.Room.getDefaultInstance()));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        roomService.createRoom(1);

        verify(roomServiceClient).createRoom("debate:1");
    }

    @Test
    void createRoom_failure_throwsLiveKitApiException() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("LiveKit unavailable"));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1))
                .isInstanceOf(LiveKitApiException.class);
    }

    @Test
    void closeRoom_callsDeleteRoomWithPrefixedName() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(204, null));
        when(roomServiceClient.deleteRoom(anyString())).thenReturn(mockCall);

        roomService.closeRoom(1);

        verify(roomServiceClient).deleteRoom("debate:1");
    }

    @Test
    void closeRoom_failure_doesNotThrow() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("Room not found"));
        when(roomServiceClient.deleteRoom(anyString())).thenReturn(mockCall);

        roomService.closeRoom(1);

        verify(roomServiceClient).deleteRoom("debate:1");
    }

    @Test
    void grantMic_callsUpdateParticipantWithCanPublishTrue() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        roomService.grantMic(1, 42);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), isNull(), any());
    }

    @Test
    void revokeMic_callsUpdateParticipantWithCanPublishFalse() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        roomService.revokeMic(1, 42);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), isNull(), any());
    }

    @Test
    void grantMic_failure_throwsLiveKitApiException() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("API error"));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.grantMic(1, 42))
                .isInstanceOf(LiveKitApiException.class);
    }

    @Test
    void updateMicMetadata_callsClientWithCorrectMetadata() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        roomService.updateMicMetadata(1, 42, "granted", 99);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), eq("{\"mic\":\"granted\",\"by\":99}"));
    }

    @Test
    void updateRaiseHandMetadata_true_callsClientWithCorrectMetadata() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        roomService.updateRaiseHandMetadata(1, 42, true);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), eq("{\"handRaised\":true}"));
    }

    @Test
    void updateRaiseHandMetadata_false_callsClientWithCorrectMetadata() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        roomService.updateRaiseHandMetadata(1, 42, false);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), eq("{\"handRaised\":false}"));
    }

    @Test
    void muteAll_mutesUserTracks() throws Exception {
        LivekitModels.ParticipantInfo participantInfo = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("10")
                .addTracks(LivekitModels.TrackInfo.newBuilder().setSid("track-10").setType(LivekitModels.TrackType.AUDIO))
                .build();

        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(participantInfo));

        Call<LivekitModels.TrackInfo> muteCall = mock(Call.class);
        when(muteCall.execute()).thenReturn(Response.success(LivekitModels.TrackInfo.getDefaultInstance()));

        when(roomServiceClient.getParticipant("debate:1", "10")).thenReturn(participantCall);
        when(roomServiceClient.mutePublishedTrack(eq("debate:1"), eq("10"), anyString(), eq(true)))
                .thenReturn(muteCall);

        roomService.muteAll(1, List.of(10));

        verify(roomServiceClient).mutePublishedTrack("debate:1", "10", "track-10", true);
    }

    @Test
    void muteAll_multipleUsers_mutesEach() throws Exception {
        LivekitModels.ParticipantInfo p10 = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("10")
                .addTracks(LivekitModels.TrackInfo.newBuilder().setSid("t-10"))
                .build();
        LivekitModels.ParticipantInfo p20 = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("20")
                .addTracks(LivekitModels.TrackInfo.newBuilder().setSid("t-20"))
                .build();

        Call<LivekitModels.ParticipantInfo> call10 = mock(Call.class);
        when(call10.execute()).thenReturn(Response.success(p10));
        Call<LivekitModels.ParticipantInfo> call20 = mock(Call.class);
        when(call20.execute()).thenReturn(Response.success(p20));

        Call<LivekitModels.TrackInfo> muteCall = mock(Call.class);
        when(muteCall.execute()).thenReturn(Response.success(LivekitModels.TrackInfo.getDefaultInstance()));

        when(roomServiceClient.getParticipant("debate:1", "10")).thenReturn(call10);
        when(roomServiceClient.getParticipant("debate:1", "20")).thenReturn(call20);
        when(roomServiceClient.mutePublishedTrack(eq("debate:1"), anyString(), anyString(), eq(true)))
                .thenReturn(muteCall);

        roomService.muteAll(1, List.of(10, 20));

        verify(roomServiceClient).mutePublishedTrack("debate:1", "10", "t-10", true);
        verify(roomServiceClient).mutePublishedTrack("debate:1", "20", "t-20", true);
    }

    @Test
    void muteAll_emptyList_doesNothing() {
        roomService.muteAll(1, List.of());

        verifyNoInteractions(roomServiceClient);
    }

    @Test
    void muteAll_participantNotFound_skipsUser() throws Exception {
        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(null));
        when(roomServiceClient.getParticipant("debate:1", "42")).thenReturn(participantCall);

        roomService.muteAll(1, List.of(42));

        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void muteAll_noTracks_doesNotMute() throws Exception {
        LivekitModels.ParticipantInfo participantInfo = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("42")
                .build();

        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(participantInfo));

        when(roomServiceClient.getParticipant("debate:1", "42")).thenReturn(participantCall);

        roomService.muteAll(1, List.of(42));

        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void removeParticipant_callsClientWithCorrectArgs() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(200, null));
        when(roomServiceClient.removeParticipant(eq("debate:1"), eq("5"))).thenReturn(mockCall);

        roomService.removeParticipant(1, 5);

        verify(roomServiceClient).removeParticipant("debate:1", "5");
    }

    @Test
    void removeParticipant_failure_doesNotThrow() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("Participant not found"));
        when(roomServiceClient.removeParticipant(eq("debate:1"), eq("5"))).thenReturn(mockCall);

        roomService.removeParticipant(1, 5);

        verify(roomServiceClient).removeParticipant("debate:1", "5");
    }
}
