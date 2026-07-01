package com.founder.debateapp.service.livekit;

import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.founder.debateapp.dto.response.debate.VoiceTokenResponse;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.exception.error.debate.NotCreatorOrModeratorException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.document.MicAuditDocumentService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VoiceService {

    private final LiveKitTokenService tokenService;
    private final DebateServiceHelper helper;
    private final DebateParticipantCacheService participantCacheService;
    private final LiveKitRoomService roomService;
    private final MicAuditDocumentService micAuditService;

    @Transactional(readOnly = true)
    public VoiceTokenResponse generateToken(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        var participant = requireCachedParticipant(debateId, userId);
        if (!"ACCEPTED".equals(participant.getStatus()) && !"CREATOR".equals(participant.getRole())) {
            throw new NotParticipantException("Only accepted participants can join voice chat");
        }
        return tokenService.generateToken(userId, debateId,
                participant.getRole(), participant.getStatus());
    }

    @Transactional
    public void grantMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = requireCachedParticipant(debateId, targetUserId);
        if (!"ACCEPTED".equals(target.getStatus())) {
            throw new InvalidDebateStatusException("Only accepted participants can receive mic access");
        }
        if ("OBSERVER".equals(target.getSide())) {
            throw new InvalidDebateStatusException("Observers cannot receive mic access");
        }

        roomService.grantMic(debateId, targetUserId);
        roomService.updateMicMetadata(debateId, targetUserId, "granted", moderatorId);
        micAuditService.saveAudit(debateId, targetUserId, "GRANTED", moderatorId, target.getSide());
    }

    @Transactional
    public void revokeMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = requireCachedParticipant(debateId, targetUserId);
        if ("CREATOR".equals(target.getRole()) || "MODERATOR".equals(target.getRole())) {
            throw new InvalidDebateStatusException("Cannot revoke mic from creator or moderator");
        }

        roomService.revokeMic(debateId, targetUserId);
        roomService.updateMicMetadata(debateId, targetUserId, "revoked", moderatorId);
        micAuditService.saveAudit(debateId, targetUserId, "REVOKED", moderatorId, null);
    }

    @Transactional
    public void requestMic(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        var participant = requireCachedParticipant(debateId, userId);
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new InvalidDebateStatusException("Only accepted participants can request mic");
        }
        if ("OBSERVER".equals(participant.getSide())) {
            throw new InvalidDebateStatusException("Observers cannot request mic");
        }

        roomService.updateRaiseHandMetadata(debateId, userId, true);
        micAuditService.saveAudit(debateId, userId, "REQUESTED", null, null);
    }

    @Transactional
    public void teamMic(Integer debateId, Integer moderatorId, ParticipantSide side) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        requireCreatorOrModerator(debateId, moderatorId);
        if (side == ParticipantSide.OBSERVER) {
            throw new InvalidDebateStatusException("Cannot grant mic to OBSERVER side");
        }

        var userIds = participantCacheService.getParticipantIdsBySide(debateId, side);
        for (Integer uid : userIds) {
            var p = requireCachedParticipant(debateId, uid);
            if (!"ACCEPTED".equals(p.getStatus())) continue;
            if ("CREATOR".equals(p.getRole()) || "MODERATOR".equals(p.getRole())) continue;

            roomService.grantMic(debateId, uid);
            roomService.updateMicMetadata(debateId, uid, "granted", moderatorId);
            micAuditService.saveAudit(debateId, uid, "GRANTED", moderatorId, side.name());
        }
    }

    @Transactional
    public void muteAll(Integer debateId, Integer moderatorId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        requireCreatorOrModerator(debateId, moderatorId);

        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        var userIds = participantCacheService.getAllParticipantIds(debateId);
        List<Integer> mutedUserIds = new ArrayList<>();
        for (Integer uid : userIds) {
            if (modIds.contains(uid)) continue;
            var p = requireCachedParticipant(debateId, uid);
            if (!"ACCEPTED".equals(p.getStatus())) continue;

            mutedUserIds.add(uid);
            micAuditService.saveAudit(debateId, uid, "REVOKED", moderatorId, null);
        }

        roomService.muteAll(debateId, mutedUserIds);
    }

    private LiveParticipantDocument requireCachedParticipant(Integer debateId, Integer userId) {
        var p = participantCacheService.findCachedParticipant(debateId, userId);
        if (p == null) {
            throw new NotParticipantException("Participant not found (cache miss or not a participant)");
        }
        return p;
    }

    private void requireCreatorOrModerator(Integer debateId, Integer userId) {
        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        if (!modIds.contains(userId)) {
            throw new NotCreatorOrModeratorException();
        }
    }
}
