package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.VoiceStateService;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mapstruct.factory.Mappers;
import retrofit2.Call;
import retrofit2.Response;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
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
class VoiceStateServiceTest {

    private static final Integer DEBATE_ID = 1;
    private static final Integer USER_ID = 42;

    @Mock
    private RoomServiceClient roomServiceClient;

    private VoiceStateService voiceStateService;

    @BeforeEach
    void setUp() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setRoomPrefix("debate:");
        LiveKitRoomService roomService = new LiveKitRoomService(properties, roomServiceClient);
        VoiceAttributesMapper attributesMapper = Mappers.getMapper(VoiceAttributesMapper.class);
        voiceStateService = new VoiceStateService(roomService, attributesMapper);
    }

    private void stubUpdateParticipantSuccess() throws Exception {
        Call<LivekitModels.ParticipantInfo> mockCall = mock(Call.class);
        when(mockCall.execute()).thenReturn(Response.success(LivekitModels.ParticipantInfo.getDefaultInstance()));
        when(roomServiceClient.updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any()))
                .thenReturn(mockCall);
    }

    @SuppressWarnings("unchecked")
    private void stubListParticipants(List<LivekitModels.ParticipantInfo> participants) throws Exception {
        Call<List<LivekitModels.ParticipantInfo>> listCall = (Call<List<LivekitModels.ParticipantInfo>>) mock(Call.class);
        when(listCall.execute()).thenReturn(Response.success(participants));
        when(roomServiceClient.listParticipants("debate:1")).thenReturn(listCall);
    }

    private void stubMutePublishedTrack() throws Exception {
        Call<LivekitModels.TrackInfo> muteCall = mock(Call.class);
        when(muteCall.execute()).thenReturn(Response.success(LivekitModels.TrackInfo.getDefaultInstance()));
        when(roomServiceClient.mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean()))
                .thenReturn(muteCall);
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> capturedAttributes() {
        ArgumentCaptor<Map<String, String>> captor =
                ArgumentCaptor.forClass((Class<Map<String, String>>) (Class<?>) Map.class);
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), any(), captor.capture());
        return captor.getValue();
    }

    private void verifyUpdateParticipantPermissionCanPublish(Boolean expected) {
        ArgumentCaptor<LivekitModels.ParticipantPermission> captor =
                ArgumentCaptor.forClass(LivekitModels.ParticipantPermission.class);
        verify(roomServiceClient).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), captor.capture(), any());
        if (expected == null) {
            assertThat(captor.getValue()).isNull();
        } else {
            assertThat(captor.getValue().getCanPublish()).isEqualTo(expected);
            assertThat(captor.getValue().getCanSubscribe()).isTrue();
        }
    }

    private LivekitModels.ParticipantInfo participantWithIdentity(String identity, Map<String, String> attributes) {
        return LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity(identity)
                .putAllAttributes(attributes)
                .build();
    }

    private LivekitModels.ParticipantInfo participantWithTracks(String identity, LivekitModels.TrackInfo... tracks) {
        LivekitModels.ParticipantInfo.Builder builder = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity(identity);
        for (LivekitModels.TrackInfo track : tracks) {
            builder.addTracks(track);
        }
        return builder.build();
    }

    private LivekitModels.TrackInfo audioTrack(String trackSid) {
        return LivekitModels.TrackInfo.newBuilder()
                .setSid(trackSid)
                .setType(LivekitModels.TrackType.AUDIO)
                .build();
    }

    private LivekitModels.TrackInfo videoTrack(String trackSid) {
        return LivekitModels.TrackInfo.newBuilder()
                .setSid(trackSid)
                .setType(LivekitModels.TrackType.VIDEO)
                .build();
    }

    @Test
    void updateMic_grant_sendsAttributesAndPermissionInSingleUpdateParticipantCall() throws Exception {
        stubUpdateParticipantSuccess();

        voiceStateService.updateMic(DEBATE_ID, USER_ID, true, 7);

        verify(roomServiceClient, times(1))
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
        verify(roomServiceClient, never()).listParticipants(anyString());
        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());

        verifyUpdateParticipantPermissionCanPublish(true);
        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes.get("cz.v")).isEqualTo("1");
        assertThat(attributes.get("cz.mic")).isEqualTo("GRANTED");
        assertThat(attributes.get("cz.micBy")).isEqualTo("7");
        assertThat(attributes).as("merge preserves hand and track keys").doesNotContainKeys("cz.hand", "cz.handAt", "cz.track");
    }

    @Test
    void updateMic_revoke_withPublishedAudioTrack_mutesDiscoveredTrackInSingleCall() throws Exception {
        stubUpdateParticipantSuccess();
        stubListParticipants(List.of(participantWithTracks("42",
                videoTrack("track-2"), audioTrack("PA_track-1"))));
        stubMutePublishedTrack();

        voiceStateService.updateMic(DEBATE_ID, USER_ID, false, 7);

        verify(roomServiceClient, times(1))
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
        verify(roomServiceClient).mutePublishedTrack("debate:1", "42", "PA_track-1", true);

        verifyUpdateParticipantPermissionCanPublish(false);
        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes.get("cz.mic")).isEqualTo("REVOKED");
        assertThat(attributes.get("cz.micBy")).isEqualTo("7");
        assertThat(attributes.get("cz.track")).isEqualTo("PA_track-1");
        assertThat(attributes).as("merge preserves hand keys").doesNotContainKeys("cz.hand", "cz.handAt");
    }

    @Test
    void updateMic_revoke_withoutPublishedAudioTrack_noMuteCallAndNoTrackKey() throws Exception {
        stubUpdateParticipantSuccess();
        stubListParticipants(List.of(participantWithTracks("42", videoTrack("track-2"))));

        voiceStateService.updateMic(DEBATE_ID, USER_ID, false, 7);

        verifyUpdateParticipantPermissionCanPublish(false);
        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes.get("cz.mic")).isEqualTo("REVOKED");
        assertThat(attributes).doesNotContainKeys("cz.track", "cz.hand", "cz.handAt");
        verify(roomServiceClient, never()).mutePublishedTrack(anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void updateHand_raise_writesHandKeysWithNullPermissionInSingleCall() throws Exception {
        stubUpdateParticipantSuccess();

        voiceStateService.updateHand(DEBATE_ID, USER_ID, true);

        verify(roomServiceClient, times(1)).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), isNull(), any());

        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes.get("cz.v")).isEqualTo("1");
        assertThat(attributes.get("cz.hand")).isEqualTo("1");
        assertThat(attributes.get("cz.handAt")).isNotEqualTo("0");
        assertThat(attributes).doesNotContainKeys("cz.mic", "cz.track");
    }

    @Test
    void raiseHand_lowered_writesHandKeysWithNullPermissionInSingleCall() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("42", Map.of("cz.hand", "0"))));
        stubUpdateParticipantSuccess();

        voiceStateService.raiseHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, times(1)).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), isNull(), any());

        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes).containsEntry("cz.v", "1");
        assertThat(attributes).containsEntry("cz.hand", "1");
        assertThat(attributes.get("cz.handAt")).isNotEqualTo("0");
    }

    @Test
    void raiseHand_alreadyRaised_noUpdateParticipantCallAndHandAtPreserved() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("42",
                Map.of("cz.hand", "1", "cz.handAt", "1717200000"))));

        voiceStateService.raiseHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, never())
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
    }

    @Test
    void lowerHand_raised_lowersHandWithNullPermissionInSingleCall() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("42", Map.of("cz.hand", "1"))));
        stubUpdateParticipantSuccess();

        voiceStateService.lowerHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, times(1)).updateParticipant(eq("debate:1"), eq("42"),
                isNull(), isNull(), isNull(), any());

        Map<String, String> attributes = capturedAttributes();
        assertThat(attributes).containsEntry("cz.v", "1");
        assertThat(attributes).containsEntry("cz.hand", "0");
        assertThat(attributes).containsEntry("cz.handAt", "0");
        assertThat(attributes).doesNotContainKeys("cz.mic", "cz.track");
    }

    @Test
    void lowerHand_alreadyLowered_noUpdateParticipantCall() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("42", Map.of("cz.hand", "0", "cz.mic", "GRANTED"))));

        voiceStateService.lowerHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, never())
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
    }

    @Test
    void lowerHand_noHandAttribute_noUpdateParticipantCall() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("42", Map.of("cz.mic", "REVOKED"))));

        voiceStateService.lowerHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, never())
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
    }

    @Test
    void lowerHand_targetNotInRoom_noUpdateParticipantCall() throws Exception {
        stubListParticipants(List.of(participantWithIdentity("10", Map.of("cz.hand", "1"))));

        voiceStateService.lowerHand(DEBATE_ID, USER_ID);

        verify(roomServiceClient, never())
                .updateParticipant(anyString(), anyString(), isNull(), isNull(), any(), any());
    }
}
