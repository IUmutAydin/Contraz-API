package com.founder.debateapp.service.livekit;

import com.founder.debateapp.exception.error.debate.LiveKitApiException;
import com.founder.debateapp.properties.LiveKitProperties;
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
        executeSwallow("deleteRoom", roomName, () -> roomServiceClient.deleteRoom(roomName).execute());
        log.info("LiveKit room deleted: {}", roomName);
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
        String roomName = roomName(debateId);
        for (Integer userId : userIds) {
            muteParticipantTracks(roomName, String.valueOf(userId));
        }
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        executeSwallow("removeParticipant", roomName,
                () -> roomServiceClient.removeParticipant(roomName, identity).execute());
        log.info("LiveKit participant removed: room={}, user={}", roomName, identity);
    }

    private void muteParticipantTracks(String roomName, String identity) {
        LivekitModels.ParticipantInfo participant = execute("getParticipant", roomName,
                () -> roomServiceClient.getParticipant(roomName, identity).execute());
        if (participant == null) {
            log.warn("LiveKit participant not found: room={}, user={}", roomName, identity);
            return;
        }
        for (LivekitModels.TrackInfo track : participant.getTracksList()) {
            execute("mutePublishedTrack", roomName,
                    () -> roomServiceClient.mutePublishedTrack(roomName, identity, track.getSid(), true).execute());
        }
        log.info("LiveKit tracks muted: room={}, user={}", roomName, identity);
    }

    private <T> T execute(String operation, String roomName, Callable<Response<T>> call) {
        try {
            Response<T> response = call.call();
            if (!response.isSuccessful()) {
                throw new LiveKitApiException(operation + " failed: HTTP " + response.code());
            }
            return response.body();
        } catch (LiveKitApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("LiveKit {} failed: room={}", operation, roomName, e);
            throw new LiveKitApiException(operation + " failed", e);
        }
    }

    private <T> T executeSwallow(String operation, String roomName, Callable<Response<T>> call) {
        try {
            return execute(operation, roomName, call);
        } catch (LiveKitApiException e) {
            log.warn("LiveKit {} skipped (may already be in target state): room={}", operation, roomName, e);
            return null;
        }
    }

    private String roomName(Integer debateId) {
        return properties.getRoomPrefix() + debateId;
    }
}
