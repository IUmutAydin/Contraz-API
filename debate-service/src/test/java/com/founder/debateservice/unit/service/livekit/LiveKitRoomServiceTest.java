package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.VoiceSpeakerSnapshot;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import retrofit2.Call;
import retrofit2.Response;

import java.util.List;
import java.util.Map;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    void createRoom_callsClientWithPrefixedNameAndExplicitTimers() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.Room.getDefaultInstance()));
        when(roomServiceClient.createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30))
                .thenReturn(mockCall);

        roomService.createRoom(1, 50, "metadata");

        verify(roomServiceClient).createRoom(eq("debate:1"), eq(120), eq(50),
                isNull(), eq("metadata"), isNull(), isNull(), isNull(), eq(30));
    }

    @Test
    void createRoom_idempotent_secondCallDoesNotThrow() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.Room.getDefaultInstance()));
        when(roomServiceClient.createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30))
                .thenReturn(mockCall);

        assertThatCode(() -> {
            roomService.createRoom(1, 50, "metadata");
            roomService.createRoom(1, 50, "metadata");
        }).doesNotThrowAnyException();

        verify(roomServiceClient, times(2))
                .createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30);
    }

    @Test
    void createRoom_failure_throwsVoiceException() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("LiveKit unavailable"));
        when(roomServiceClient.createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1, 50, "metadata"))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void createRoom_notFound_throwsVoiceProviderUnavailable() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1, 50, "metadata"))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));
    }

    @Test
    void createRoom_serverError_throwsVoiceProviderUnavailable() throws Exception {
        Call<LivekitModels.Room> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(500));
        when(roomServiceClient.createRoom("debate:1", 120, 50, null, "metadata", null, null, null, 30))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.createRoom(1, 50, "metadata"))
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
    void updateMicState_granted_sendsPermissionAndAttributesInSingleCall() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);
        Map<String, String> attributes = Map.of("cz.v", "1", "cz.mic", "GRANTED");

        roomService.updateMicState(1, 42, true, attributes);

        verify(roomServiceClient, never()).updateParticipant(anyString(), anyString(), isNull(), isNull(), any());
        ArgumentCaptor<LivekitModels.ParticipantPermission> permissionCaptor =
                ArgumentCaptor.forClass(LivekitModels.ParticipantPermission.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> attributesCaptor = ArgumentCaptor.forClass((Class<Map<String, String>>) (Class<?>) Map.class);
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), permissionCaptor.capture(), attributesCaptor.capture());
        assertThat(permissionCaptor.getValue().getCanPublish()).isTrue();
        assertThat(permissionCaptor.getValue().getCanSubscribe()).isTrue();
        assertThat(attributesCaptor.getValue()).isEqualTo(attributes);
    }

    @Test
    void updateMicState_revoked_sendsCanPublishFalseAndAttributes() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);

        roomService.updateMicState(1, 42, false, Map.of("cz.mic", "REVOKED"));

        ArgumentCaptor<LivekitModels.ParticipantPermission> permissionCaptor =
                ArgumentCaptor.forClass(LivekitModels.ParticipantPermission.class);
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), permissionCaptor.capture(), any());
        assertThat(permissionCaptor.getValue().getCanPublish()).isFalse();
    }

    @Test
    void updateMicState_participantNotFound_returnsFalseAsNoOp() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);

        boolean applied = roomService.updateMicState(1, 42, true, Map.of());

        assertThat(applied).isFalse();
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), isNull(), any(), any());
    }

    @Test
    void updateMicState_applied_returnsTrue() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);

        assertThat(roomService.updateMicState(1, 42, true, Map.of())).isTrue();
    }

    @Test
    void updateMicState_failure_throwsVoiceException() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenThrow(new RuntimeException("API error"));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.updateMicState(1, 42, true, Map.of()))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void updateParticipantAttributes_sendsNullPermissionAndAttributesInSingleCall() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);
        Map<String, String> attributes = Map.of("cz.v", "1", "cz.hand", "1");

        roomService.updateParticipantAttributes(1, 42, attributes);

        ArgumentCaptor<LivekitModels.ParticipantPermission> permissionCaptor =
                ArgumentCaptor.forClass(LivekitModels.ParticipantPermission.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> attributesCaptor = ArgumentCaptor.forClass((Class<Map<String, String>>) (Class<?>) Map.class);
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), permissionCaptor.capture(), attributesCaptor.capture());
        assertThat(permissionCaptor.getValue()).isNull();
        assertThat(attributesCaptor.getValue()).isEqualTo(attributes);
    }

    @Test
    void updateParticipantAttributes_participantNotFound_returnsFalseAsNoOp() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);

        boolean applied = roomService.updateParticipantAttributes(1, 42, Map.of());

        assertThat(applied).isFalse();
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"), isNull(), isNull(), any(), any());
    }

    @Test
    void listParticipantAttributes_returnsAttributesOfIdentity() throws Exception {
        stubListParticipants(List.of(
                participant(List.of(), Map.of("cz.hand", "1"), "10"),
                participant(List.of(), Map.of("cz.mic", "GRANTED"), "42")));

        Map<String, String> attributes = roomService.listParticipantAttributes(1, 42);

        assertThat(attributes).containsEntry("cz.mic", "GRANTED");
    }

    @Test
    void listParticipantAttributes_identityMissing_returnsEmptyMap() throws Exception {
        stubListParticipants(List.of(participant(List.of(), Map.of("cz.hand", "1"), "10")));

        Map<String, String> attributes = roomService.listParticipantAttributes(1, 42);

        assertThat(attributes).isEmpty();
    }

    @Test
    void listParticipantAttributes_roomMissing_returnsEmptyMap() throws Exception {
        stubListParticipantsError(404);

        Map<String, String> attributes = roomService.listParticipantAttributes(1, 42);

        assertThat(attributes).isEmpty();
    }

    @Test
    void listPublishedAudioTrack_identityWithAudioTrack_returnsTrackSid() throws Exception {
        stubListParticipants(List.of(participant(
                List.of(track("track-2", LivekitModels.TrackType.VIDEO), track("track-1", LivekitModels.TrackType.AUDIO)),
                Map.of(), "42")));

        assertThat(roomService.listPublishedAudioTrack(1, 42)).isEqualTo("track-1");
    }

    @Test
    void listPublishedAudioTrack_videoTrackOnly_returnsNull() throws Exception {
        stubListParticipants(List.of(participant(
                List.of(track("track-2", LivekitModels.TrackType.VIDEO)), Map.of(), "42")));

        assertThat(roomService.listPublishedAudioTrack(1, 42)).isNull();
    }

    @Test
    void listPublishedAudioTrack_otherIdentityTrack_returnsNull() throws Exception {
        stubListParticipants(List.of(participant(
                List.of(track("track-1", LivekitModels.TrackType.AUDIO)), Map.of(), "10")));

        assertThat(roomService.listPublishedAudioTrack(1, 42)).isNull();
    }

    @Test
    void listPublishedAudioTrack_roomMissing_returnsNull() throws Exception {
        stubListParticipantsError(404);

        assertThat(roomService.listPublishedAudioTrack(1, 42)).isNull();
    }

    @Test
    void listSpeakers_countsPublishingNonModeratorsExcludingCreatorAndModerator() throws Exception {
        stubListParticipants(List.of(
                speakerParticipant("1", true, "CREATOR"),
                speakerParticipant("2", true, "MODERATOR"),
                speakerParticipant("10", true, "PARTICIPANT"),
                speakerParticipant("20", true, "PARTICIPANT"),
                speakerParticipant("30", false, "PARTICIPANT")));

        VoiceSpeakerSnapshot snapshot = roomService.listSpeakers(1);

        assertThat(snapshot.activeSpeakerCount()).isEqualTo(2);
        assertThat(snapshot.isGranted(10)).isTrue();
        assertThat(snapshot.isGranted(1)).isTrue();
        assertThat(snapshot.isGranted(30)).isFalse();
    }

    @Test
    void listSpeakers_publisherWithoutRoleAttribute_isCounted() throws Exception {
        stubListParticipants(List.of(speakerParticipant("10", true, null)));

        VoiceSpeakerSnapshot snapshot = roomService.listSpeakers(1);

        assertThat(snapshot.activeSpeakerCount()).isEqualTo(1);
        assertThat(snapshot.isGranted(10)).isTrue();
    }

    @Test
    void listSpeakers_roomMissing_returnsEmptySnapshot() throws Exception {
        stubListParticipantsError(404);

        VoiceSpeakerSnapshot snapshot = roomService.listSpeakers(1);

        assertThat(snapshot.activeSpeakerCount()).isZero();
        assertThat(snapshot.isGranted(42)).isFalse();
    }

    @Test
    void listSpeakers_providerError_throwsVoiceProviderUnavailable() throws Exception {
        stubListParticipantsError(500);

        assertThatThrownBy(() -> roomService.listSpeakers(1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));
    }

    @Test
    void mutePublishedTrack_mutesGivenTrackSidWithMuteTrue() throws Exception {
        stubMutePublishedTrack();

        roomService.mutePublishedTrack(1, 42, "track-1");

        verify(roomServiceClient).mutePublishedTrack("debate:1", "42", "track-1", true);
    }

    @Test
    void mutePublishedTrack_roomGone_swallowsError() throws Exception {
        Call<LivekitModels.TrackInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(mockCall);

        roomService.mutePublishedTrack(1, 42, "track-1");

        verify(roomServiceClient).mutePublishedTrack("debate:1", "42", "track-1", true);
    }

    @Test
    void mutePublishedTrack_serverError_throwsVoiceProviderUnavailable() throws Exception {
        Call<LivekitModels.TrackInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(500));
        when(roomServiceClient.mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(mockCall);

        assertThatThrownBy(() -> roomService.mutePublishedTrack(1, 42, "track-1"))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));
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

    @Test
    void removeParticipant_participantMissing_isSilentNoOp() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.removeParticipant(eq("debate:1"), eq("5"))).thenReturn(mockCall);

        assertThatCode(() -> roomService.removeParticipant(1, 5)).doesNotThrowAnyException();
    }

    @Test
    void closeRoom_roomMissing_isSilentNoOp() throws Exception {
        Call<Void> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(errorResponse(404));
        when(roomServiceClient.deleteRoom(anyString())).thenReturn(mockCall);

        assertThatCode(() -> roomService.closeRoom(1)).doesNotThrowAnyException();

        verify(roomServiceClient).deleteRoom("debate:1");
    }

    @SuppressWarnings("unchecked")
    private void stubListParticipants(List<LivekitModels.ParticipantInfo> participants) throws Exception {
        Call<List<LivekitModels.ParticipantInfo>> listCall = (Call<List<LivekitModels.ParticipantInfo>>) mock(Call.class);
        when(listCall.execute()).thenReturn(Response.success(participants));
        when(roomServiceClient.listParticipants("debate:1")).thenReturn(listCall);
    }

    @SuppressWarnings("unchecked")
    private void stubListParticipantsError(int statusCode) throws Exception {
        Call<List<LivekitModels.ParticipantInfo>> listCall = (Call<List<LivekitModels.ParticipantInfo>>) mock(Call.class);
        when(listCall.execute()).thenReturn(errorResponse(statusCode));
        when(roomServiceClient.listParticipants("debate:1")).thenReturn(listCall);
    }

    private void stubMutePublishedTrack() throws Exception {
        Call<LivekitModels.TrackInfo> muteCall = mock(Call.class);
        when(muteCall.execute()).thenReturn(Response.success(LivekitModels.TrackInfo.getDefaultInstance()));
        when(roomServiceClient.mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(muteCall);
    }

    private LivekitModels.ParticipantInfo participant(List<LivekitModels.TrackInfo> tracks,
                                                      Map<String, String> attributes,
                                                      String identity) {
        LivekitModels.ParticipantInfo.Builder builder = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity(identity)
                .putAllAttributes(attributes);
        for (LivekitModels.TrackInfo track : tracks) {
            builder.addTracks(track);
        }
        return builder.build();
    }

    private LivekitModels.ParticipantInfo speakerParticipant(String identity, boolean canPublish, String role) {
        LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(canPublish)
                .setCanSubscribe(true)
                .build();
        LivekitModels.ParticipantInfo.Builder builder = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity(identity)
                .setPermission(permission);
        if (role != null) {
            builder.putAttributes(VoiceAttributesMapper.ROLE_KEY, role);
        }
        return builder.build();
    }

    private LivekitModels.TrackInfo track(String trackSid, LivekitModels.TrackType type) {
        return LivekitModels.TrackInfo.newBuilder()
                .setSid(trackSid)
                .setType(type)
                .build();
    }

    private <T> Response<T> errorResponse(int statusCode) {
        return Response.error(statusCode, ResponseBody.create((okhttp3.MediaType) null, "LiveKit error"));
    }
}
