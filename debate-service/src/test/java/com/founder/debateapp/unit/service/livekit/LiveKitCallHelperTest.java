package com.founder.debateapp.unit.service.livekit;

import com.founder.debateapp.exception.error.debate.LiveKitApiException;
import com.founder.debateapp.service.livekit.LiveKitCallHelper;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import retrofit2.Call;
import retrofit2.Response;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LiveKitCallHelperTest {

    @Mock
    private RoomServiceClient roomServiceClient;

    @InjectMocks
    private LiveKitCallHelper callHelper;

    @Test
    void createRoom_success_noException() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.Room.getDefaultInstance()));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        callHelper.createRoom("debate:1");

        verify(roomServiceClient).createRoom("debate:1");
    }

    @Test
    void createRoom_failure_throwsLiveKitApiException() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("LiveKit unavailable"));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        assertThatThrownBy(() -> callHelper.createRoom("debate:1"))
                .isInstanceOf(LiveKitApiException.class);
    }

    @Test
    void deleteRoom_failure_doesNotThrow() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("Room not found"));
        when(roomServiceClient.deleteRoom(anyString())).thenReturn(mockCall);

        callHelper.deleteRoom("debate:1");

        verify(roomServiceClient).deleteRoom("debate:1");
    }

    @Test
    void updateMicPermission_success_callsClientWithCorrectArgs() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        callHelper.updateMicPermission("debate:1", "42", true);

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), isNull(), any());
    }

    @Test
    void updateMicPermission_failure_throwsLiveKitApiException() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("API error"));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> callHelper.updateMicPermission("debate:1", "42", true))
                .isInstanceOf(LiveKitApiException.class);
    }

    @Test
    void updateParticipantMetadata_success_callsClientWithCorrectMetadata() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        callHelper.updateParticipantMetadata("debate:1", "42", "{\"mic\":\"granted\"}");

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), eq("{\"mic\":\"granted\"}"));
    }

    @Test
    void updateParticipantMetadata_failure_throwsLiveKitApiException() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("API error"));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> callHelper.updateParticipantMetadata("debate:1", "42", "{}"))
                .isInstanceOf(LiveKitApiException.class);
    }

    @Test
    void mutePublishedTracks_success_callsClient() throws Exception {
        LivekitModels.ParticipantInfo participantInfo = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("42")
                .addTracks(LivekitModels.TrackInfo.newBuilder().setSid("track-1").setType(LivekitModels.TrackType.AUDIO))
                .addTracks(LivekitModels.TrackInfo.newBuilder().setSid("track-2").setType(LivekitModels.TrackType.AUDIO))
                .build();

        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(participantInfo));

        Call<LivekitModels.TrackInfo> muteCall = mock(Call.class);
        when(muteCall.execute()).thenReturn(Response.success(LivekitModels.TrackInfo.getDefaultInstance()));

        when(roomServiceClient.getParticipant("debate:1", "42")).thenReturn(participantCall);
        when(roomServiceClient.mutePublishedTrack(eq("debate:1"), eq("42"), anyString(), eq(true)))
                .thenReturn(muteCall);

        callHelper.mutePublishedTracks("debate:1", "42", true);

        verify(roomServiceClient).mutePublishedTrack("debate:1", "42", "track-1", true);
        verify(roomServiceClient).mutePublishedTrack("debate:1", "42", "track-2", true);
    }

    @Test
    void mutePublishedTracks_noTracks_doesNothing() throws Exception {
        LivekitModels.ParticipantInfo participantInfo = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("42")
                .build();

        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(participantInfo));

        when(roomServiceClient.getParticipant("debate:1", "42")).thenReturn(participantCall);

        callHelper.mutePublishedTracks("debate:1", "42", true);

        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void mutePublishedTracks_participantNotFound_doesNothing() throws Exception {
        Call<LivekitModels.ParticipantInfo> participantCall = mock(Call.class);
        when(participantCall.execute()).thenReturn(Response.success(null));

        when(roomServiceClient.getParticipant("debate:1", "42")).thenReturn(participantCall);

        callHelper.mutePublishedTracks("debate:1", "42", true);

        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());
    }
}
