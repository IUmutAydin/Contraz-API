package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.LiveKitTokenService;
import com.founder.debateservice.service.livekit.VoiceService;
import com.founder.debateservice.service.livekit.VoiceRoomSettings;
import com.founder.debateservice.service.livekit.VoiceSpeakerSnapshot;
import com.founder.debateservice.service.livekit.VoiceStateService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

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
    private VoiceStateService voiceStateService;

    @Mock
    private DebateParticipantCacheService participantCacheService;

    @Mock
    private DebateDocumentHelper debateDocumentHelper;

    @Mock
    private LiveKitRoomService roomService;

    @Mock
    private DebateRepository debateRepository;

    private VoiceService voiceService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        voiceService = new VoiceService(tokenService, voiceStateService,
                participantCacheService, debateDocumentHelper, roomService,
                debateRepository, objectMapper, new LiveKitProperties());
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

    private Debate activeDebate() {
        return Debate.builder()
                .id(1)
                .title("Test")
                .visibility(DebateVisibility.PUBLIC)
                .maxParticipants(2)
                .build();
    }

    private VoiceRoomSettings expectedRoomSettings() {
        return new VoiceRoomSettings(2,
                "{\"debateId\":1,\"title\":\"Test\",\"visibility\":\"PUBLIC\"}");
    }

    @Test
    void generateToken_acceptedParticipant_returnsToken() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        var expectedToken = tokenResponse("jwt-token");
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "FOR", "ACCEPTED")).thenReturn(expectedToken);

        var result = voiceService.generateToken(1, 42);

        assertThat(result.token()).isEqualTo("jwt-token");
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "FOR", "ACCEPTED");
    }

    @Test
    void generateToken_createsRoomBeforeGeneratingToken() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "FOR", "ACCEPTED")).thenReturn(tokenResponse("jwt-token"));

        voiceService.generateToken(1, 42);

        var roomSettings = expectedRoomSettings();
        InOrder inOrder = inOrder(roomService, tokenService);
        inOrder.verify(roomService).createRoom(1, roomSettings.maxParticipants() + 1, roomSettings.metadata());
        inOrder.verify(tokenService).generateToken(42, 1, "PARTICIPANT", "FOR", "ACCEPTED");
    }

    @Test
    void generateToken_usesMaxParticipantsPlusOneForLiveKitRoomCapacity() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));

        voiceService.generateToken(1, 42);

        var roomSettings = expectedRoomSettings();
        verify(roomService).createRoom(1, roomSettings.maxParticipants() + 1, roomSettings.metadata());
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "FOR", "ACCEPTED");
    }

    @Test
    void generateToken_roomCreationFails_throwsProviderUnavailableAndGeneratesNoToken() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        doThrow(new VoiceException(VOICE_PROVIDER_UNAVAILABLE))
                .when(roomService).createRoom(1, 3, "{\"debateId\":1,\"title\":\"Test\",\"visibility\":\"PUBLIC\"}");

        assertThatThrownBy(() -> voiceService.generateToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));

        verifyNoInteractions(tokenService);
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
        var participant = buildParticipantDoc(1, 42, "AGAINST", "CREATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        when(tokenService.generateToken(42, 1, "CREATOR", "AGAINST", "ACCEPTED")).thenReturn(tokenResponse("jwt-token"));

        voiceService.generateToken(1, 42);

        verify(tokenService).generateToken(42, 1, "CREATOR", "AGAINST", "ACCEPTED");
    }

    @Test
    void refreshToken_acceptedParticipant_returnsToken() {
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "OBSERVER", "ACCEPTED"))
                .thenReturn(tokenResponse("refreshed-token"));

        var result = voiceService.refreshToken(1, 42);

        assertThat(result.token()).isEqualTo("refreshed-token");
        verify(debateDocumentHelper).ensureReadAccess(1, 42);
        verify(tokenService).generateToken(42, 1, "PARTICIPANT", "OBSERVER", "ACCEPTED");
    }

    @Test
    void refreshToken_createsRoomBeforeGeneratingToken() {
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        when(tokenService.generateToken(42, 1, "PARTICIPANT", "OBSERVER", "ACCEPTED"))
                .thenReturn(tokenResponse("refreshed-token"));

        voiceService.refreshToken(1, 42);

        var roomSettings = expectedRoomSettings();
        InOrder inOrder = inOrder(roomService, tokenService);
        inOrder.verify(roomService).createRoom(1, roomSettings.maxParticipants() + 1, roomSettings.metadata());
        inOrder.verify(tokenService).generateToken(42, 1, "PARTICIPANT", "OBSERVER", "ACCEPTED");
    }

    @Test
    void refreshToken_roomCreationFails_throwsProviderUnavailableAndGeneratesNoToken() {
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(activeDebate()));
        doThrow(new VoiceException(VOICE_PROVIDER_UNAVAILABLE))
                .when(roomService).createRoom(1, 3, "{\"debateId\":1,\"title\":\"Test\",\"visibility\":\"PUBLIC\"}");

        assertThatThrownBy(() -> voiceService.refreshToken(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_PROVIDER_UNAVAILABLE));

        verifyNoInteractions(tokenService);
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
        when(roomService.listSpeakers(1)).thenReturn(snapshot(0));

        voiceService.grantMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, true, 1);
    }

    @Test
    void grantMic_notModerator_throwsNotCreatorOrModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.grantMic(1, 2, 42))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void grantMic_targetNotInDebate_silentNoOpWithoutAnyCall() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(null);

        assertThatCode(() -> voiceService.grantMic(1, 1, 42)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService, roomService);
    }

    @Test
    void grantMic_observerTarget_grantsMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);
        when(roomService.listSpeakers(1)).thenReturn(snapshot(0));

        voiceService.grantMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, true, 1);
    }

    @Test
    void grantMic_nonAcceptedTarget_throwsVoiceActionForbidden() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        assertThatThrownBy(() -> voiceService.grantMic(1, 1, 42))
                .isInstanceOf(VoiceException.class);

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void grantMic_speakerCeilingFull_throwsSpeakerCapacityReachedWithoutGrant() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);
        when(roomService.listSpeakers(1)).thenReturn(snapshot(10));

        assertThatThrownBy(() -> voiceService.grantMic(1, 1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_SPEAKER_CAPACITY_REACHED));

        verifyNoInteractions(voiceStateService);
        verify(roomService, only()).listSpeakers(1);
    }

    @Test
    void grantMic_speakerCeilingFull_alreadyGrantedTarget_grantsIdempotently() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);
        when(roomService.listSpeakers(1)).thenReturn(snapshot(10, 42));

        voiceService.grantMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, true, 1);
    }

    @Test
    void grantMic_speakerCeilingFull_moderatorTarget_grantsWithoutCeilingCheck() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "MODERATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.grantMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, true, 1);
        verifyNoInteractions(roomService);
    }

    @Test
    void grantMic_oneSlotBelowCeiling_grantsMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);
        when(roomService.listSpeakers(1)).thenReturn(snapshot(9));

        voiceService.grantMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, true, 1);
    }

    @Test
    void revokeMic_targetNotInDebate_silentNoOpWithoutStateCall() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(null);

        assertThatCode(() -> voiceService.revokeMic(1, 1, 42)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void revokeMic_creatorTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 1, "FOR", "CREATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 1)).thenReturn(target);

        voiceService.revokeMic(1, 1, 1);

        verify(voiceStateService).updateMic(1, 1, false, 1);
    }

    @Test
    void revokeMic_moderatorTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 2, "FOR", "MODERATOR", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 2)).thenReturn(target);

        voiceService.revokeMic(1, 1, 2);

        verify(voiceStateService).updateMic(1, 2, false, 1);
    }

    @Test
    void revokeMic_participantTarget_revokesMic() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.revokeMic(1, 1, 42);

        verify(voiceStateService).updateMic(1, 42, false, 1);
    }

    @Test
    void requestMic_acceptedParticipant_raisesHand() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.requestMic(1, 42);

        verify(voiceStateService).raiseHand(1, 42);
    }

    @Test
    void requestMic_observer_raisesHand() {
        var participant = buildParticipantDoc(1, 42, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.requestMic(1, 42);

        verify(voiceStateService).raiseHand(1, 42);
    }

    @Test
    void requestMic_nonAccepted_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.requestMic(1, 42))
                .isInstanceOf(VoiceException.class);

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void lowerHand_acceptedParticipant_lowersHand() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        voiceService.lowerHand(1, 42);

        verify(voiceStateService).lowerHand(1, 42);
    }

    @Test
    void lowerHand_participantNotInVoiceRoom_isNoOpWithoutStateCall() {
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(null);

        assertThatCode(() -> voiceService.lowerHand(1, 42)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void lowerHand_notAcceptedParticipant_throwsVoiceActionForbidden() {
        var participant = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "INVITED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(participant);

        assertThatThrownBy(() -> voiceService.lowerHand(1, 42))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void clearHand_byModerator_clearsTargetRaisedHand() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        var target = buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED");
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(target);

        voiceService.clearHand(1, 1, 42);

        verify(voiceStateService).lowerHand(1, 42);
    }

    @Test
    void clearHand_targetNotCached_isNoOpWithoutStateCall() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.findCachedParticipant(1, 42)).thenReturn(null);

        assertThatCode(() -> voiceService.clearHand(1, 1, 42)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void clearHand_notModerator_throwsNotCreatorOrModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.clearHand(1, 2, 42))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(voiceStateService);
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

        verify(voiceStateService).updateMic(1, 10, true, 1);
        verify(voiceStateService).updateMic(1, 20, true, 1);
        verify(voiceStateService).updateMic(1, 40, false, 1);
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

        verify(voiceStateService).updateMic(1, 20, true, 1);
        verify(voiceStateService).updateMic(1, 10, false, 1);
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

        verify(voiceStateService).updateMic(1, 10, true, 1);
        verify(voiceStateService, never()).updateMic(1, 99, false, 1);
    }

    @Test
    void teamMic_emptyGrantTargetsAfterCacheFilter_isNoOpWithoutRevokes() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(99));
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);

        assertThatCode(() -> voiceService.teamMic(1, 1, ParticipantSide.FOR)).doesNotThrowAnyException();

        verify(voiceStateService, never()).updateMic(1, 99, true, 1);
        verifyNoInteractions(voiceStateService, roomService);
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

        verify(voiceStateService).updateMic(1, 10, true, 1);
        verify(voiceStateService, never()).updateMic(1, 2, false, 1);
        verify(voiceStateService, never()).updateMic(1, 3, false, 1);
    }

    @Test
    void teamMic_observerSide_throwsVoiceActionForbidden() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.teamMic(1, 1, ParticipantSide.OBSERVER))
                .isInstanceOf(VoiceException.class);

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void teamMic_targetCountExceedsCeiling_throwsSpeakerCapacityReachedWithoutAnyAction() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        List<Integer> targetIds = List.of(10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(targetIds);
        for (Integer uid : targetIds) {
            when(participantCacheService.findCachedParticipant(1, uid))
                    .thenReturn(buildParticipantDoc(1, uid, "FOR", "PARTICIPANT", "ACCEPTED"));
        }

        assertThatThrownBy(() -> voiceService.teamMic(1, 1, ParticipantSide.FOR))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_SPEAKER_CAPACITY_REACHED));

        verifyNoInteractions(voiceStateService, roomService);
    }

    @Test
    void teamMic_targetSideHoldsAllActiveSpeakers_targetCountWithinCeiling_grantsTargetSide() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        List<Integer> targetIds = List.of(10, 11, 12, 13, 14, 15, 16);
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(targetIds);
        for (Integer uid : targetIds) {
            when(participantCacheService.findCachedParticipant(1, uid))
                    .thenReturn(buildParticipantDoc(1, uid, "FOR", "PARTICIPANT", "ACCEPTED"));
        }
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.AGAINST))
                .thenReturn(List.of());
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.OBSERVER))
                .thenReturn(List.of());
        lenient().when(roomService.listSpeakers(1)).thenReturn(snapshot(10));

        assertThatCode(() -> voiceService.teamMic(1, 1, ParticipantSide.FOR)).doesNotThrowAnyException();

        for (Integer uid : targetIds) {
            verify(voiceStateService).updateMic(1, uid, true, 1);
        }
        verifyNoInteractions(roomService);
    }

    @Test
    void teamMic_emptyTargetSet_isNoOpWithoutCapacityCheck() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getParticipantIdsBySide(1, ParticipantSide.FOR))
                .thenReturn(List.of(99));
        when(participantCacheService.findCachedParticipant(1, 99)).thenReturn(null);

        assertThatCode(() -> voiceService.teamMic(1, 1, ParticipantSide.FOR)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService, roomService);
    }

    @Test
    void muteAll_revokesEachParticipantExceptCreatorAndModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1, 2));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 2, 42, 43));

        voiceService.muteAll(1, 1);

        verify(voiceStateService).updateMic(1, 42, false, 1);
        verify(voiceStateService).updateMic(1, 43, false, 1);
        verify(voiceStateService, never()).updateMic(1, 1, false, 1);
        verify(voiceStateService, never()).updateMic(1, 2, false, 1);
    }

    @Test
    void muteAll_singleModerator_mutesAllAcceptedParticipants() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(10, 20));

        voiceService.muteAll(1, 1);

        verify(voiceStateService).updateMic(1, 10, false, 1);
        verify(voiceStateService).updateMic(1, 20, false, 1);
    }

    @Test
    void muteAll_emptyRoom_isNoOpWithoutAnyCall() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1));

        assertThatCode(() -> voiceService.muteAll(1, 1)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService, roomService);
    }

    @Test
    void grantAll_grantsEachParticipantExceptCreatorAndModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1, 2));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 2, 42, 43));
        when(participantCacheService.findCachedParticipant(1, 42))
                .thenReturn(buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED"));
        when(participantCacheService.findCachedParticipant(1, 43))
                .thenReturn(buildParticipantDoc(1, 43, "AGAINST", "PARTICIPANT", "ACCEPTED"));
        when(roomService.listSpeakers(1)).thenReturn(snapshot(0));

        voiceService.grantAll(1, 1);

        verify(voiceStateService).updateMic(1, 42, true, 1);
        verify(voiceStateService).updateMic(1, 43, true, 1);
        verify(voiceStateService, never()).updateMic(1, 1, true, 1);
        verify(voiceStateService, never()).updateMic(1, 2, true, 1);
    }

    @Test
    void grantAll_skipsTargetsMissingFromCache() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 42, 43));
        when(participantCacheService.findCachedParticipant(1, 42))
                .thenReturn(buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED"));
        when(participantCacheService.findCachedParticipant(1, 43)).thenReturn(null);
        when(roomService.listSpeakers(1)).thenReturn(snapshot(0));

        voiceService.grantAll(1, 1);

        verify(voiceStateService).updateMic(1, 42, true, 1);
        verify(voiceStateService, never()).updateMic(1, 43, true, 1);
    }

    @Test
    void grantAll_emptyRoom_isNoOpWithoutCapacityCheck() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1));

        assertThatCode(() -> voiceService.grantAll(1, 1)).doesNotThrowAnyException();

        verifyNoInteractions(voiceStateService, roomService);
    }

    @Test
    void grantAll_speakerCeilingExceeded_throwsSpeakerCapacityReachedWithoutAnyAction() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 42, 43));
        when(participantCacheService.findCachedParticipant(1, 42))
                .thenReturn(buildParticipantDoc(1, 42, "FOR", "PARTICIPANT", "ACCEPTED"));
        when(participantCacheService.findCachedParticipant(1, 43))
                .thenReturn(buildParticipantDoc(1, 43, "AGAINST", "PARTICIPANT", "ACCEPTED"));
        when(roomService.listSpeakers(1)).thenReturn(snapshot(9));

        assertThatThrownBy(() -> voiceService.grantAll(1, 1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_SPEAKER_CAPACITY_REACHED));

        verifyNoInteractions(voiceStateService);
        verify(roomService, only()).listSpeakers(1);
    }

    @Test
    void grantAll_alreadyGrantedTargetsDoNotCountAgainstCapacity_updatesAllTargets() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        List<Integer> targetIds = List.of(30, 40, 50, 60, 70);
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 30, 40, 50, 60, 70));
        for (Integer uid : targetIds) {
            when(participantCacheService.findCachedParticipant(1, uid))
                    .thenReturn(buildParticipantDoc(1, uid, "FOR", "PARTICIPANT", "ACCEPTED"));
        }
        when(roomService.listSpeakers(1)).thenReturn(snapshot(8, 30, 40, 50));

        voiceService.grantAll(1, 1);

        for (Integer uid : targetIds) {
            verify(voiceStateService).updateMic(1, uid, true, 1);
        }
    }

    @Test
    void grantAll_newGrantsExceedCeiling_throwsSpeakerCapacityReachedWithoutAnyAction() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));
        List<Integer> targetIds = List.of(30, 40, 50, 60, 70);
        when(participantCacheService.getAllParticipantIds(1)).thenReturn(List.of(1, 30, 40, 50, 60, 70));
        for (Integer uid : targetIds) {
            when(participantCacheService.findCachedParticipant(1, uid))
                    .thenReturn(buildParticipantDoc(1, uid, "FOR", "PARTICIPANT", "ACCEPTED"));
        }
        when(roomService.listSpeakers(1)).thenReturn(snapshot(8));

        assertThatThrownBy(() -> voiceService.grantAll(1, 1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_SPEAKER_CAPACITY_REACHED));

        verifyNoInteractions(voiceStateService);
        verify(roomService, only()).listSpeakers(1);
    }

    @Test
    void grantAll_notModerator_throwsNotCreatorOrModerator() {
        when(participantCacheService.getCreatorAndModeratorIds(1)).thenReturn(List.of(1));

        assertThatThrownBy(() -> voiceService.grantAll(1, 2))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(voiceStateService);
    }

    @Test
    void teamMic_forSide_alsoRevokesObservers() {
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

        verify(voiceStateService).updateMic(1, 10, true, 1);
        verify(voiceStateService).updateMic(1, 30, false, 1);
    }

    private VoiceTokenResponse tokenResponse(String tokenValue) {
        return VoiceTokenResponse.builder()
                .token(tokenValue).url("https://livekit.example.com")
                .roomName("debate:1").expiresAt(Instant.now().plusSeconds(900))
                .canPublish(false).canSubscribe(true).build();
    }

    private VoiceSpeakerSnapshot snapshot(int activeSpeakerCount, Integer... grantedUserIds) {
        Set<String> granted = Arrays.stream(grantedUserIds)
                .map(String::valueOf)
                .collect(Collectors.toSet());
        return new VoiceSpeakerSnapshot(activeSpeakerCount, granted);
    }
}
