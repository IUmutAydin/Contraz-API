package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import retrofit2.Call;
import retrofit2.Response;

import java.util.List;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.VOICE_PARTICIPANT_NOT_FOUND;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.VOICE_ROOM_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;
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
    void createRoom_failure_throwsVoiceException() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("LiveKit unavailable"));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void createRoom_notFound_throwsVoiceRoomNotFound() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ROOM_NOT_FOUND));
    }

    @Test
    void createRoom_serverError_throwsVoiceProviderUnavailable() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(500));
        when(roomServiceClient.createRoom(anyString())).thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));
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
    void grantMic_failure_throwsVoiceException() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("API error"));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.grantMic(1, 42))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void grantMic_participantNotFound_throwsVoiceParticipantNotFound() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.grantMic(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PARTICIPANT_NOT_FOUND));
    }

    @Test
    void revokeMic_participantNotFound_throwsVoiceParticipantNotFound() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.revokeMic(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PARTICIPANT_NOT_FOUND));
    }

    @Test
    void updateMicMetadata_participantNotFound_throwsVoiceParticipantNotFound() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), anyString()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.updateMicMetadata(1, 42, "granted", 1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PARTICIPANT_NOT_FOUND));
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
    void muteAll_revokesEachUserMic() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        roomService.muteAll(1, List.of(10));

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("10"), isNull(), isNull(), any());
    }

    @Test
    void muteAll_multipleUsers_revokesEach() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any()))
                .thenReturn(mockCall);

        roomService.muteAll(1, List.of(10, 20));

        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("10"), isNull(), isNull(), any());
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("20"), isNull(), isNull(), any());
    }

    @Test
    void muteAll_emptyList_doesNothing() {
        roomService.muteAll(1, List.of());

        verifyNoInteractions(roomServiceClient);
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

    private <T> Response<T> errorResponse(int statusCode) {
        return Response.error(statusCode, ResponseBody.create((okhttp3.MediaType) null, "LiveKit error"));
    }
}
