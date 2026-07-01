package com.founder.debateapp.unit.service.livekit;

import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.founder.debateapp.dto.response.debate.VoiceTokenResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.document.MicAuditDocumentService;
import com.founder.debateapp.service.livekit.LiveKitRoomService;
import com.founder.debateapp.service.livekit.LiveKitTokenService;
import com.founder.debateapp.service.livekit.VoiceService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoiceServiceTest {

    @Mock
    private LiveKitTokenService tokenService;

    @Mock
    private DebateServiceHelper helper;

    @Mock
    private DebateParticipantCacheService participantCacheService;

    @Mock
    private LiveKitRoomService roomService;

    @Mock
    private MicAuditDocumentService micAuditService;

    @InjectMocks
    private VoiceService voiceService;

    private Debate buildLiveDebate(Integer id) {
        return Debate.builder()
                .id(id).creatorId(1).title("Test Debate")
                .status(DebateStatus.LIVE)
                .format(DebateFormat.ONE_VS_ONE)
                .visibility(DebateVisibility.PUBLIC)
                .build();
    }

    private LiveParticipantDocument buildParticipantDoc(Integer debateId, Integer userId,
                                                        String side, String role, String status) {
        return LiveParticipantDocument.builder()
                .id(debateId + ":" + userId)
                .debateId(debateId)
                .userId(userId)
                .side(side)
                .role(role)
                .status(status)
                .build();
    }

    @Test
    void generateToken_acceptedParticipant_returnsToken() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        var expectedToken = VoiceTokenResponse.builder()
                .token("jwt-token").url("https://livekit.example.com")
                .roomName("debate:1").expiresAt(Instant.now().plusSeconds(3600))
                .canPublish(false).canSubscribe(true).build();
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "ACCEPTED")).thenReturn(expectedToken);

        var result = voiceService.generateToken(1, 42);

        assertThat(result.token()).isEqualTo("jwt-token");
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "ACCEPTED");
    }

    @Test
    void generateToken_notParticipant_throwsNotParticipant() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);

        assertThatThrownBy(() -> voiceService.generateToken(1, 99))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void generateToken_nonAcceptedParticipant_throwsNotParticipant() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.generateToken(1, 42))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void grantMic_byModerator_grantsMicToTarget() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(micAuditService).saveAudit(1, 42, "GRANTED", 1, "FOR");
        verify(roomService).grantMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "granted", 1);
    }

    @Test
    void grantMic_notModerator_throwsNotCreatorOrModerator() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.grantMic(1, 2, 42))
                .isInstanceOf(NotCreatorOrModeratorException.class);
    }

    @Test
    void grantMic_observerTarget_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.grantMic(1, 1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void grantMic_nonAcceptedTarget_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.grantMic(1, 1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void grantMic_writesAudit() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(micAuditService).saveAudit(1, 42, "GRANTED", 1, "FOR");
    }

    @Test
    void grantMic_callsLiveKitGrantMic() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(roomService).grantMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "granted", 1);
    }

    @Test
    void revokeMic_creatorTarget_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 1, "FOR", "CREATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 1)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.revokeMic(1, 1, 1))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void revokeMic_moderatorTarget_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 2, "FOR", "MODERATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 2)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.revokeMic(1, 1, 2))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void revokeMic_participantTarget_revokesMic() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.revokeMic(1, 1, 42);

        verify(micAuditService).saveAudit(1, 42, "REVOKED", 1, null);
        verify(roomService).revokeMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "revoked", 1);
    }

    @Test
    void requestMic_acceptedParticipant_requestsMic() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.requestMic(1, 42);

        verify(micAuditService).saveAudit(1, 42, "REQUESTED", null, null);
        verify(roomService).updateRaiseHandMetadata(1, 42, true);
    }

    @Test
    void requestMic_observer_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.requestMic(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void requestMic_nonAccepted_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.requestMic(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void teamMic_forSide_grantsToAllAccepted() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var p1 = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var p2 = buildParticipantDoc(1, 20, "FOR", "PARTICIPANT", "ACCEPTED");
        var p3 = buildParticipantDoc(1, 30, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10, 20, 30));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(p1);
        when(participantCacheService.findCachedParticipant(1, 20)).thenReturn(p2);
        when(participantCacheService.findCachedParticipant(1, 30)).thenReturn(p3);

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(micAuditService, times(2)).saveAudit(anyInt(), anyInt(), eq("GRANTED"), eq(1), eq("FOR"));
        verify(roomService).grantMic(1, 10);
        verify(roomService).grantMic(1, 20);
        verify(roomService, never()).grantMic(1, 30);
    }

    @Test
    void teamMic_observerSide_throwsInvalidDebateStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.teamMic(1, 1, ParticipantSide.OBSERVER))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void muteAll_skipsCreatorAndModerator() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1, 2));
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        var invited = buildParticipantDoc(1, 99, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 2, 42, 99));
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(invited);

        voiceService.muteAll(1, 1);

        verify(micAuditService, times(1)).saveAudit(1, 42, "REVOKED", 1, null);
        verify(roomService).muteAll(1, List.of(42));
    }

    @Test
    void muteAll_writesAuditForMuted() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doNothing().when(helper).checkLiveStatus(debate);
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var p1 = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var p2 = buildParticipantDoc(1, 20, "AGAINST", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(10, 20));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(p1);
        when(participantCacheService.findCachedParticipant(1, 20)).thenReturn(p2);

        voiceService.muteAll(1, 1);

        verify(micAuditService, times(2)).saveAudit(anyInt(), anyInt(), eq("REVOKED"), eq(1), isNull());
        verify(roomService).muteAll(1, List.of(10, 20));
    }
}
