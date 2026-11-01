package com.founder.debateservice.service.livekit;

import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VoiceService {

    private final LiveKitTokenService tokenService;
    private final DebateParticipantCacheService participantCacheService;
    private final LiveKitRoomService roomService;
    private final DebateDocumentHelper debateDocumentHelper;

    @Transactional(readOnly = true)
    public VoiceTokenResponse generateToken(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireVoiceParticipant(debateId, userId);
        return tokenService.generateToken(userId, debateId,
                participant.getRole(), participant.getStatus());
    }

    @Transactional(readOnly = true)
    public VoiceTokenResponse refreshToken(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireVoiceParticipant(debateId, userId);
        return tokenService.generateToken(userId, debateId,
                participant.getRole(), participant.getStatus());
    }

    @Transactional
    public void grantMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = requireCachedParticipant(debateId, targetUserId);
        if (!"ACCEPTED".equals(target.getStatus())) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        roomService.grantMic(debateId, targetUserId);
        roomService.updateMicMetadata(debateId, targetUserId, "granted", moderatorId);
    }

    @Transactional
    public void revokeMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        requireCachedParticipant(debateId, targetUserId);

        roomService.revokeMic(debateId, targetUserId);
        roomService.updateMicMetadata(debateId, targetUserId, "revoked", moderatorId);
    }

    @Transactional
    public void requestMic(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireCachedParticipant(debateId, userId);
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        roomService.updateRaiseHandMetadata(debateId, userId, true);
    }

    public void lowerHand(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = participantCacheService.findCachedParticipant(debateId, userId);
        if (participant == null) {
            return;
        }
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        roomService.updateRaiseHandMetadata(debateId, userId, false);
    }

    @Transactional
    public void teamMic(Integer debateId, Integer moderatorId, ParticipantSide side) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);
        if (side == ParticipantSide.OBSERVER) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        var userIds = participantCacheService.getParticipantIdsBySide(debateId, side);
        for (Integer uid : userIds) {
            var p = participantCacheService.findCachedParticipant(debateId, uid);
            if (p == null) continue;
            if ("CREATOR".equals(p.getRole()) || "MODERATOR".equals(p.getRole())) continue;

            roomService.grantMic(debateId, uid);
            roomService.updateMicMetadata(debateId, uid, "granted", moderatorId);
        }

        var otherSides = side == ParticipantSide.FOR
                ? List.of(ParticipantSide.AGAINST, ParticipantSide.OBSERVER)
                : List.of(ParticipantSide.FOR, ParticipantSide.OBSERVER);
        for (ParticipantSide otherSide : otherSides) {
            var otherIds = participantCacheService.getParticipantIdsBySide(debateId, otherSide);
            for (Integer uid : otherIds) {
                var p = participantCacheService.findCachedParticipant(debateId, uid);
                if (p == null) continue;
                if ("CREATOR".equals(p.getRole()) || "MODERATOR".equals(p.getRole())) continue;

                roomService.revokeMic(debateId, uid);
                roomService.updateMicMetadata(debateId, uid, "revoked", moderatorId);
            }
        }
    }

    @Transactional
    public void muteAll(Integer debateId, Integer moderatorId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        var userIds = participantCacheService.getAllParticipantIds(debateId);
        List<Integer> mutedUserIds = new ArrayList<>();
        for (Integer uid : userIds) {
            if (modIds.contains(uid)) continue;
            mutedUserIds.add(uid);
        }

        roomService.muteAll(debateId, mutedUserIds);
    }

    @Transactional
    public void grantAll(Integer debateId, Integer moderatorId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        var userIds = participantCacheService.getAllParticipantIds(debateId);
        List<Integer> grantedUserIds = new ArrayList<>();
        for (Integer uid : userIds) {
            if (modIds.contains(uid)) continue;
            grantedUserIds.add(uid);
        }

        roomService.grantAll(debateId, grantedUserIds);
    }

    private LiveParticipantDocument requireVoiceParticipant(Integer debateId, Integer userId) {
        var participant = participantCacheService.findCachedParticipant(debateId, userId);
        if (participant == null
                || (!"ACCEPTED".equals(participant.getStatus()) && !"CREATOR".equals(participant.getRole()))) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }
        return participant;
    }

    private LiveParticipantDocument requireCachedParticipant(Integer debateId, Integer userId) {
        var p = participantCacheService.findCachedParticipant(debateId, userId);
        if (p == null) {
            throw new ParticipantException(BusinessErrorCodes.PARTICIPATION_REQUIRED);
        }
        return p;
    }

    private void requireCreatorOrModerator(Integer debateId, Integer userId) {
        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        if (!modIds.contains(userId)) {
            throw new DebateException(BusinessErrorCodes.MANAGEMENT_PERMISSION_REQUIRED);
        }
    }
}
