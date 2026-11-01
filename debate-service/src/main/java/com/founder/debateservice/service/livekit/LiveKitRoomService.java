package com.founder.debateservice.service.livekit;

import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.properties.LiveKitProperties;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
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
        execute("createRoom", roomName, Target.ROOM, () -> roomServiceClient.createRoom(roomName).execute());
        log.info("LiveKit room created: {}", roomName);
    }

    public void closeRoom(Integer debateId) {
        String roomName = roomName(debateId);
        try {
            execute("deleteRoom", roomName, Target.ROOM, () -> roomServiceClient.deleteRoom(roomName).execute());
            log.info("LiveKit room deleted: {}", roomName);
        } catch (VoiceException e) {
            log.warn("Failed to delete LiveKit room (may be closed): {}", roomName, e);
        }
    }

    public void grantMic(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        updatePermission(roomName, identity, true);
        log.info("LiveKit mic granted: room={}, user={}", roomName, identity);
    }

    public void revokeMic(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        updatePermission(roomName, identity, false);
        log.info("LiveKit mic revoked: room={}, user={}", roomName, identity);
        mutePublishedAudioTrack(roomName, identity);
    }

    public void updateMicMetadata(Integer debateId, Integer userId, String state, Integer byModeratorId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        updateMicState(roomName, identity, state, byModeratorId);
        log.info("LiveKit metadata updated: room={}, user={}, state={}", roomName, identity, state);
    }

    public void updateRaiseHandMetadata(Integer debateId, Integer userId, boolean raised) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        String metadata = String.format("{\"handRaised\":%b}", raised);
        execute("updateParticipant", roomName, Target.PARTICIPANT,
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
            execute("removeParticipant", roomName, Target.PARTICIPANT,
                    () -> roomServiceClient.removeParticipant(roomName, identity).execute());
            log.info("LiveKit participant removed: room={}, user={}", roomName, identity);
        } catch (VoiceException e) {
            log.warn("Failed to remove LiveKit participant (may have left): room={}, user={}", roomName, identity, e);
        }
    }

    private void updatePermission(String roomName, String identity, boolean grant) {
        LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(grant)
                .setCanSubscribe(true)
                .build();
        execute("updateParticipant", roomName, Target.PARTICIPANT,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, permission).execute());
    }

    private void updateMicState(String roomName, String identity, String state, Integer byModeratorId) {
        String metadata = String.format("{\"mic\":\"%s\",\"by\":%d}", state, byModeratorId);
        execute("updateParticipant", roomName, Target.PARTICIPANT,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, metadata).execute());
    }

    private void mutePublishedAudioTrack(String roomName, String identity) {
        try {
            var participants = execute("listParticipants", roomName, Target.ROOM,
                    () -> roomServiceClient.listParticipants(roomName).execute());
            var trackSid = participants.stream()
                    .filter(participant -> identity.equals(participant.getIdentity()))
                    .flatMap(participant -> participant.getTracksList().stream())
                    .filter(track -> track.getType() == LivekitModels.TrackType.AUDIO)
                    .map(track -> track.getSid())
                    .findFirst()
                    .orElse(null);
            if (trackSid == null) {
                log.debug("No published audio track to mute: room={}, user={}", roomName, identity);
                return;
            }
            execute("mutePublishedTrack", roomName, Target.PARTICIPANT,
                    () -> roomServiceClient.mutePublishedTrack(roomName, identity, trackSid, true).execute());
            log.info("LiveKit audio track muted: room={}, user={}, track={}", roomName, identity, trackSid);
        } catch (VoiceException e) {
            if (e.getErrorCode() == BusinessErrorCodes.VOICE_ROOM_NOT_FOUND
                    || e.getErrorCode() == BusinessErrorCodes.VOICE_PARTICIPANT_NOT_FOUND) {
                log.debug("Skipped audio track mute (room or participant gone): room={}, user={}", roomName, identity);
                return;
            }
            throw e;
        }
    }

    private <T> T execute(String operation, String roomName, Target target, Callable<Response<T>> call) {
        try {
            Response<T> response = call.call();
            if (!response.isSuccessful()) {
                log.error("LiveKit {} failed with HTTP status {}: room={}", operation, response.code(), roomName);
                throw new VoiceException(resolveErrorCode(response.code(), target));
            }
            return response.body();
        } catch (VoiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("LiveKit {} failed: room={}", operation, roomName, e);
            throw new VoiceException(BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE, e);
        }
    }

    private BusinessErrorCodes resolveErrorCode(int statusCode, Target target) {
        if (statusCode == HttpURLConnection.HTTP_NOT_FOUND
                && target == Target.PARTICIPANT) {
            return BusinessErrorCodes.VOICE_PARTICIPANT_NOT_FOUND;
        }
        if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
            return BusinessErrorCodes.VOICE_ROOM_NOT_FOUND;
        }
        return BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE;
    }

    private enum Target {
        ROOM, PARTICIPANT
    }

    private String roomName(Integer debateId) {
        return properties.getRoomPrefix() + debateId;
    }
}
