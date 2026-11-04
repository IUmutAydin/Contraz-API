package com.founder.debateservice.service.livekit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class VoiceService {

    private final LiveKitTokenService tokenService;
    private final VoiceStateService voiceStateService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateDocumentHelper debateDocumentHelper;
    private final LiveKitRoomService roomService;
    private final DebateRepository debateRepository;
    private final ObjectMapper objectMapper;
    private final LiveKitProperties properties;

    @Transactional(readOnly = true)
    public VoiceTokenResponse generateToken(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireVoiceParticipant(debateId, userId);
        ensureRoom(debateId);
        return tokenService.generateToken(userId, debateId,
                participant.getRole(), participant.getSide(), participant.getStatus());
    }

    @Transactional(readOnly = true)
    public VoiceTokenResponse refreshToken(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireVoiceParticipant(debateId, userId);
        ensureRoom(debateId);
        return tokenService.generateToken(userId, debateId,
                participant.getRole(), participant.getSide(), participant.getStatus());
    }

    public Optional<VoiceRoomSettings> findRoomSettings(Integer debateId) {
        return debateRepository.findByIdAndDeletedFalse(debateId)
                .map(debate -> new VoiceRoomSettings(debate.getMaxParticipants(), roomMetadata(debate)));
    }

    private String roomMetadata(Debate debate) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("debateId", debate.getId());
        snapshot.put("title", debate.getTitle());
        snapshot.put("visibility", debate.getVisibility().name());
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize voice room metadata", e);
        }
    }

    private void ensureRoom(Integer debateId) {
        var settings = findRoomSettings(debateId)
                .orElseThrow(() -> new DebateException(BusinessErrorCodes.DEBATE_NOT_FOUND));
        roomService.createRoom(debateId, settings.maxParticipants() + 1, settings.metadata());
    }

    @Transactional
    public void grantMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = participantCacheService.findCachedParticipant(debateId, targetUserId);
        if (target == null) {
            return;
        }
        if (!"ACCEPTED".equals(target.getStatus())) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        if (!isModeratorRole(target)) {
            var snapshot = roomService.listSpeakers(debateId);
            if (!snapshot.isGranted(targetUserId)) {
                requireAdditionalCapacity(snapshot, 1);
            }
        }

        voiceStateService.updateMic(debateId, targetUserId, true, moderatorId);
    }

    @Transactional
    public void revokeMic(Integer debateId, Integer moderatorId, Integer targetUserId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = participantCacheService.findCachedParticipant(debateId, targetUserId);
        if (target == null) {
            return;
        }

        voiceStateService.updateMic(debateId, targetUserId, false, moderatorId);
    }

    @Transactional
    public void requestMic(Integer debateId, Integer userId) {
        debateDocumentHelper.ensureReadAccess(debateId, userId);
        var participant = requireCachedParticipant(debateId, userId);
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        voiceStateService.raiseHand(debateId, userId);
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

        voiceStateService.lowerHand(debateId, userId);
    }

    @Transactional
    public void clearHand(Integer debateId, Integer moderatorId, Integer targetUserId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var target = participantCacheService.findCachedParticipant(debateId, targetUserId);
        if (target == null) {
            return;
        }

        voiceStateService.lowerHand(debateId, targetUserId);
    }

    @Transactional
    public void teamMic(Integer debateId, Integer moderatorId, ParticipantSide side) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);
        if (side == ParticipantSide.OBSERVER) {
            throw new VoiceException(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN);
        }

        var userIds = participantCacheService.getParticipantIdsBySide(debateId, side);
        List<Integer> grantTargets = new ArrayList<>();
        for (Integer uid : userIds) {
            var p = participantCacheService.findCachedParticipant(debateId, uid);
            if (p == null) continue;
            if (isModeratorRole(p)) continue;
            grantTargets.add(uid);
        }
        if (grantTargets.isEmpty()) {
            return;
        }

        requireAbsoluteCapacity(grantTargets.size());

        for (Integer uid : grantTargets) {
            voiceStateService.updateMic(debateId, uid, true, moderatorId);
        }

        var otherSides = side == ParticipantSide.FOR
                ? List.of(ParticipantSide.AGAINST, ParticipantSide.OBSERVER)
                : List.of(ParticipantSide.FOR, ParticipantSide.OBSERVER);
        for (ParticipantSide otherSide : otherSides) {
            var otherIds = participantCacheService.getParticipantIdsBySide(debateId, otherSide);
            for (Integer uid : otherIds) {
                var p = participantCacheService.findCachedParticipant(debateId, uid);
                if (p == null) continue;
                if (isModeratorRole(p)) continue;

                voiceStateService.updateMic(debateId, uid, false, moderatorId);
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
        if (mutedUserIds.isEmpty()) {
            return;
        }

        for (Integer uid : mutedUserIds) {
            voiceStateService.updateMic(debateId, uid, false, moderatorId);
        }
    }

    @Transactional
    public void grantAll(Integer debateId, Integer moderatorId) {
        debateDocumentHelper.ensureReadAccess(debateId, moderatorId);
        requireCreatorOrModerator(debateId, moderatorId);

        var modIds = participantCacheService.getCreatorAndModeratorIds(debateId);
        var userIds = participantCacheService.getAllParticipantIds(debateId);
        List<Integer> grantTargets = new ArrayList<>();
        for (Integer uid : userIds) {
            if (modIds.contains(uid)) continue;
            if (participantCacheService.findCachedParticipant(debateId, uid) == null) continue;
            grantTargets.add(uid);
        }
        if (grantTargets.isEmpty()) {
            return;
        }

        var snapshot = roomService.listSpeakers(debateId);
        var newGrantCount = 0;
        for (Integer uid : grantTargets) {
            if (!snapshot.isGranted(uid)) {
                newGrantCount++;
            }
        }
        requireAdditionalCapacity(snapshot, newGrantCount);

        for (Integer uid : grantTargets) {
            voiceStateService.updateMic(debateId, uid, true, moderatorId);
        }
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

    private boolean isModeratorRole(LiveParticipantDocument participant) {
        return "CREATOR".equals(participant.getRole()) || "MODERATOR".equals(participant.getRole());
    }

    private void requireAbsoluteCapacity(int requestedSpeakers) {
        if (requestedSpeakers > properties.getMaxSpeakers()) {
            throw new VoiceException(BusinessErrorCodes.VOICE_SPEAKER_CAPACITY_REACHED);
        }
    }

    private void requireAdditionalCapacity(VoiceSpeakerSnapshot snapshot, int additionalSpeakers) {
        if (snapshot.activeSpeakerCount() + additionalSpeakers > properties.getMaxSpeakers()) {
            throw new VoiceException(BusinessErrorCodes.VOICE_SPEAKER_CAPACITY_REACHED);
        }
    }
}
