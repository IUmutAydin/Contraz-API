package com.founder.debateapp.service.livekit;

import com.founder.debateapp.properties.LiveKitProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LiveKitRoomService {

    private final LiveKitProperties properties;
    private final LiveKitCallHelper callHelper;

    public void createRoom(Integer debateId) {
        callHelper.createRoom(properties.getRoomPrefix() + debateId);
    }

    public void closeRoom(Integer debateId) {
        callHelper.deleteRoom(properties.getRoomPrefix() + debateId);
    }

    public void grantMic(Integer debateId, Integer userId) {
        callHelper.updateMicPermission(properties.getRoomPrefix() + debateId, String.valueOf(userId), true);
    }

    public void revokeMic(Integer debateId, Integer userId) {
        callHelper.updateMicPermission(properties.getRoomPrefix() + debateId, String.valueOf(userId), false);
    }

    public void updateMicMetadata(Integer debateId, Integer userId, String state, Integer byModeratorId) {
        String metadata = String.format("{\"mic\":\"%s\",\"by\":%d}", state, byModeratorId);
        callHelper.updateParticipantMetadata(properties.getRoomPrefix() + debateId, String.valueOf(userId), metadata);
    }

    public void updateRaiseHandMetadata(Integer debateId, Integer userId, boolean raised) {
        String metadata = String.format("{\"handRaised\":%b}", raised);
        callHelper.updateParticipantMetadata(properties.getRoomPrefix() + debateId, String.valueOf(userId), metadata);
    }

    public void muteAll(Integer debateId, List<Integer> userIds) {
        for (Integer userId : userIds) {
            callHelper.mutePublishedTracks(properties.getRoomPrefix() + debateId, String.valueOf(userId), true);
        }
    }
}
