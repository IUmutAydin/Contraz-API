package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.LiveKitTokenService;
import com.founder.debateservice.service.livekit.VoiceService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoiceServiceTest {

    @Mock
    private LiveKitTokenService tokenService;

    @Mock
    private DebateParticipantCacheService participantCacheService;

    @Mock
    private LiveKitRoomService roomService;

    @Mock
    private DebateDocumentHelper debateDocumentHelper;

    @InjectMocks
    private VoiceService voiceService;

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
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        var expectedToken = VoiceTokenResponse.builder()
                .token("jwt-token").url("https://livekit.example.com")
                .roomName("debate:1").expiresAt(Instant.now().plusSeconds(900))
                .canPublish(false).canSubscribe(true).build();
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "ACCEPTED")).thenReturn(expectedToken);

        var result = voiceService.generateToken(1, 42);

        assertThat(result.token()).isEqualTo("jwt-token");
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "ACCEPTED");
    }

    @Test
    void generateToken_notParticipant_throwsVoiceActionForbidden() {
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);

        assertThatThrownBy(() -> voiceService.generateToken(1, 99))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));
    }

    @Test
    void generateToken_blockedUser_throwsAccessDeniedBeforeParticipantLookup() {
        doThrow(new DebateException(DEBATE_ACCESS_FORBIDDEN)).when(debateDocumentHelper).ensureReadAccess(1, 99);

        assertThatThrownBy(() -> voiceService.generateToken(1, 99))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(participantCacheService, tokenService);
    }

    @Test
    void generateToken_kickedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "KICKED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.generateToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(tokenService);
    }

    @Test
    void generateToken_declinedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "DECLINED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.generateToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(tokenService);
    }

    @Test
    void generateToken_invitedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.generateToken(1, 42))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void generateToken_creatorRole_returnsToken() {
        var participant = buildParticipantDoc(1, 42, "FOR", "CREATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        var expectedToken = VoiceTokenResponse.builder()
                .token("jwt-token").url("https://livekit.example.com")
                .roomName("debate:1").expiresAt(Instant.now().plusSeconds(900))
                .canPublish(true).canSubscribe(true).build();
        when(tokenService.generateToken(42, 1, "CREATOR", "ACCEPTED")).thenReturn(expectedToken);

        voiceService.generateToken(1, 42);

        verify(tokenService).generateToken(42, 1, "CREATOR", "ACCEPTED");
    }

    @Test
    void refreshToken_acceptedParticipant_returnsToken() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        var expectedToken = VoiceTokenResponse.builder()
                .token("refreshed-token").url("https://livekit.example.com")
                .roomName("debate:1").expiresAt(Instant.now().plusSeconds(900))
                .canPublish(false).canSubscribe(true).build();
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "ACCEPTED")).thenReturn(expectedToken);

        var result = voiceService.refreshToken(1, 42);

        assertThat(result.token()).isEqualTo("refreshed-token");
        verify(debateDocumentHelper).ensureReadAccess(1, 42);
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "ACCEPTED");
    }

    @Test
    void refreshToken_kickedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "KICKED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.refreshToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(tokenService);
    }

    @Test
    void refreshToken_declinedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "DECLINED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.refreshToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(tokenService);
    }

    @Test
    void refreshToken_notParticipant_throwsVoiceActionForbidden() {
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);

        assertThatThrownBy(() -> voiceService.refreshToken(1, 99))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));
    }

    @Test
    void grantMic_byModerator_grantsMicToTarget() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(roomService).grantMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "granted", 1);
    }

    @Test
    void grantMic_notModerator_throwsNotCreatorOrModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.grantMic(1, 2, 42))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void grantMic_observerTarget_grantsMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(roomService).grantMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "granted", 1);
    }

    @Test
    void grantMic_nonAcceptedTarget_throwsInvalidDebateStatus() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.grantMic(1, 1, 42))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void grantMic_callsLiveKitGrantMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(roomService).grantMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "granted", 1);
    }

    @Test
    void revokeMic_creatorTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 1, "FOR", "CREATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 1)).thenReturn(target);

        voiceService.revokeMic(1, 1, 1);

        verify(roomService).revokeMic(1, 1);
        verify(roomService).updateMicMetadata(1, 1, "revoked", 1);
    }

    @Test
    void revokeMic_moderatorTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 2, "FOR", "MODERATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 2)).thenReturn(target);

        voiceService.revokeMic(1, 1, 2);

        verify(roomService).revokeMic(1, 2);
        verify(roomService).updateMicMetadata(1, 2, "revoked", 1);
    }

    @Test
    void revokeMic_participantTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.revokeMic(1, 1, 42);

        verify(roomService).revokeMic(1, 42);
        verify(roomService).updateMicMetadata(1, 42, "revoked", 1);
    }

    @Test
    void requestMic_acceptedParticipant_requestsMic() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.requestMic(1, 42);

        verify(roomService).updateRaiseHandMetadata(1, 42, true);
    }

    @Test
    void requestMic_observer_requestsMic() {
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.requestMic(1, 42);

        verify(roomService).updateRaiseHandMetadata(1, 42, true);
    }

    @Test
    void requestMic_nonAccepted_throwsInvalidDebateStatus() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.requestMic(1, 42))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void lowerHand_acceptedParticipant_lowersHand() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.lowerHand(1, 42);

        verify(roomService).updateRaiseHandMetadata(1, 42, false);
    }

    @Test
    void lowerHand_participantNotInVoiceRoom_isNoOpWithoutLiveKitCall() {
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(null);

        assertThatCode(() -> voiceService.lowerHand(1, 42)).doesNotThrowAnyException();

        verifyNoInteractions(roomService);
    }

    @Test
    void lowerHand_notAcceptedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.lowerHand(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(roomService);
    }

    @Test
    void teamMic_forSide_grantsToAllAndRevokesOppositeSide() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var p1 = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var p2 = buildParticipantDoc(1, 20, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10, 20));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(p1);
        when(participantCacheService.findCachedParticipant(1, 20)).thenReturn(p2);
        var opposite = buildParticipantDoc(1, 40, "AGAINST", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of(40));
        when(participantCacheService.findCachedParticipant(1, 40)).thenReturn(opposite);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(roomService).grantMic(1, 10);
        verify(roomService).grantMic(1, 20);
        verify(roomService).revokeMic(1, 40);
        verify(roomService).updateMicMetadata(1, 40, "revoked", 1);
    }

    @Test
    void teamMic_againstSide_revokesOppositeForSide() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var forParticipant = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var againstParticipant = buildParticipantDoc(1, 20, "AGAINST", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of(20));
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10));
        when(participantCacheService.findCachedParticipant(1, 20)).thenReturn(againstParticipant);
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(forParticipant);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());

        voiceService.teamMic(1, 1, ParticipantSide.AGAINST);

        verify(roomService).grantMic(1, 20);
        verify(roomService).revokeMic(1, 10);
        verify(roomService).updateMicMetadata(1, 10, "revoked", 1);
    }

    @Test
    void teamMic_revokesOppositeSide_skipsCacheMissWithoutException() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var forParticipant = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(forParticipant);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of(99));
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(roomService).grantMic(1, 10);
        verify(roomService, never()).revokeMic(1, 99);
    }

    @Test
    void teamMic_grantsSide_skipsCacheMissWithoutException() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(99));
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);
        var opposite = buildParticipantDoc(1, 20, "AGAINST", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of(20));
        when(participantCacheService.findCachedParticipant(1, 20)).thenReturn(opposite);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(roomService, never()).grantMic(1, 99);
        verify(roomService).revokeMic(1, 20);
    }

    @Test
    void teamMic_revokesOppositeSide_skipsCreatorAndModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var forParticipant = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var oppositeCreator = buildParticipantDoc(1, 2, "AGAINST", "CREATOR", "ACCEPTED");
        var oppositeModerator = buildParticipantDoc(1, 3, "AGAINST", "MODERATOR", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10));
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of(2, 3));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(forParticipant);
        when(participantCacheService.findCachedParticipant(1, 2)).thenReturn(oppositeCreator);
        when(participantCacheService.findCachedParticipant(1, 3)).thenReturn(oppositeModerator);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(roomService).grantMic(1, 10);
        verify(roomService, never()).revokeMic(1, 2);
        verify(roomService, never()).revokeMic(1, 3);
    }

    @Test
    void teamMic_observerSide_throwsInvalidDebateStatus() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.teamMic(1, 1, ParticipantSide.OBSERVER))
                .isInstanceOf(VoiceException.class);
    }

    @Test
    void muteAll_skipsCreatorAndModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1, 2));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 2, 42));

        voiceService.muteAll(1, 1);

        verify(roomService).muteAll(1, List.of(42));
    }

    @Test
    void muteAll_mutesAllAcceptedParticipants() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(10, 20));

        voiceService.muteAll(1, 1);

        verify(roomService).muteAll(1, List.of(10, 20));
    }

    @Test
    void grantAll_skipsCreatorAndModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1, 2));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 2, 42));

        voiceService.grantAll(1, 1);

        verify(roomService).grantAll(1, List.of(42));
    }

    @Test
    void grantAll_grantsAllAcceptedParticipants() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(10, 20));

        voiceService.grantAll(1, 1);

        verify(roomService).grantAll(1, List.of(10, 20));
    }

    @Test
    void grantAll_notModerator_throwsNotCreatorOrModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.grantAll(1, 2))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void teamMic_forSide_alsoMutesObservers() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var forP = buildParticipantDoc(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
        var observer = buildParticipantDoc(1, 30, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(10));
        when(participantCacheService.findCachedParticipant(1, 10)).thenReturn(forP);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of());
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of(30));
        when(participantCacheService.findCachedParticipant(1, 30)).thenReturn(observer);

        voiceService.teamMic(1, 1, ParticipantSide.FOR);

        verify(roomService).grantMic(1, 10);
        verify(roomService).revokeMic(1, 30);
        verify(roomService).updateMicMetadata(1, 30, "revoked", 1);
    }
}
