package com.founder.debateservice.service.livekit;

import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.properties.LiveKitProperties;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.Callable;

import retrofit2.Response;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiveKitRoomService {

    private final LiveKitProperties properties;
    private final RoomServiceClient roomServiceClient;

    public void createRoom(Integer debateId) {
        String roomName = roomName(debateId);
        execute("createRoom", roomName, () -> roomServiceClient.createRoom(roomName).execute());
        log.info("LiveKit room created: {}", roomName);
    }

    public void closeRoom(Integer debateId) {
        String roomName = roomName(debateId);
        try {
            execute("deleteRoom", roomName, () -> roomServiceClient.deleteRoom(roomName).execute());
            log.info("LiveKit room deleted: {}", roomName);
        } catch (VoiceException e) {
            log.warn("Failed to delete LiveKit room (may be closed): {}", roomName, e);
        }
    }

    public void grantMic(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(true)
                .setCanSubscribe(true)
                .build();
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, permission).execute());
        log.info("LiveKit mic granted: room={}, user={}", roomName, identity);
    }

    public void revokeMic(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(false)
                .setCanSubscribe(true)
                .build();
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, permission).execute());
        log.info("LiveKit mic revoked: room={}, user={}", roomName, identity);
    }

    public void updateMicMetadata(Integer debateId, Integer userId, String state, Integer byModeratorId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        String metadata = String.format("{\"mic\":\"%s\",\"by\":%d}", state, byModeratorId);
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, metadata).execute());
        log.info("LiveKit metadata updated: room={}, user={}, state={}", roomName, identity, state);
    }

    public void updateRaiseHandMetadata(Integer debateId, Integer userId, boolean raised) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        String metadata = String.format("{\"handRaised\":%b}", raised);
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, metadata).execute());
        log.info("LiveKit raise hand: room={}, user={}, raised={}", roomName, identity, raised);
    }

    public void muteAll(Integer debateId, List<Integer> userIds) {
        for (Integer userId : userIds) {
            revokeMic(debateId, userId);
        }
    }

    public void grantAll(Integer debateId, List<Integer> userIds) {
        for (Integer userId : userIds) {
            grantMic(debateId, userId);
        }
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        try {
            execute("removeParticipant", roomName,
                    () -> roomServiceClient.removeParticipant(roomName, identity).execute());
            log.info("LiveKit participant removed: room={}, user={}", roomName, identity);
        } catch (VoiceException e) {
            log.warn("Failed to remove LiveKit participant (may have left): room={}, user={}", roomName, identity, e);
        }
    }

    private <T> T execute(String operation, String roomName, Callable<Response<T>> call) {
        try {
            Response<T> response = call.call();
            if (!response.isSuccessful()) {
                throw new VoiceException(BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE);
            }
            return response.body();
        } catch (VoiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("LiveKit {} failed: room={}", operation, roomName, e);
            throw new VoiceException(BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE, e);
        }
    }

    private String roomName(Integer debateId) {
        return properties.getRoomPrefix() + debateId;
    }
}
