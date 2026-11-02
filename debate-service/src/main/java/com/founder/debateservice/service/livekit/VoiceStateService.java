package com.founder.debateservice.service.livekit;

import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class VoiceStateService {

    private final LiveKitRoomService roomService;
    private final VoiceAttributesMapper attributesMapper;

    public void updateMic(Integer debateId, Integer userId, boolean grant, Integer moderatorId) {
        String trackSid = grant ? null : roomService.listPublishedAudioTrack(debateId, userId);
        VoiceAttributesState delta = VoiceAttributesState.builder()
                .mic(grant ? VoiceAttributesMapper.MIC_GRANTED : VoiceAttributesMapper.MIC_REVOKED)
                .micBy(moderatorId)
                .micAt(Instant.now().getEpochSecond())
                .track(trackSid)
                .build();
        roomService.updateMicState(debateId, userId, grant, attributesMapper.toAttributes(delta));
        if (!grant && trackSid != null) {
            roomService.mutePublishedTrack(debateId, userId, trackSid);
        }
    }

    public void updateHand(Integer debateId, Integer userId, boolean raised) {
        roomService.updateParticipantAttributes(debateId, userId,
                attributesMapper.toAttributes(handDelta(raised)));
    }

    public void lowerHand(Integer debateId, Integer userId) {
        if (isHandRaised(debateId, userId)) {
            updateHand(debateId, userId, false);
        }
    }

    public void raiseHand(Integer debateId, Integer userId) {
        if (isHandRaised(debateId, userId)) {
            return;
        }
        updateHand(debateId, userId, true);
    }

    private boolean isHandRaised(Integer debateId, Integer userId) {
        return VoiceAttributesMapper.HAND_RAISED
                .equals(roomService.listParticipantAttributes(debateId, userId).get(VoiceAttributesMapper.HAND_KEY));
    }

    private VoiceAttributesState handDelta(boolean raised) {
        return VoiceAttributesState.builder()
                .hand(raised ? 1 : 0)
                .handAt(raised ? Instant.now().getEpochSecond() : 0L)
                .build();
    }
}
