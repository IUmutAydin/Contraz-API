package com.founder.debateservice.service.livekit;

import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

import retrofit2.Response;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiveKitRoomService {

    private static final int EMPTY_TIMEOUT_SECONDS = 120;
    private static final int DEPARTURE_TIMEOUT_SECONDS = 30;

    private final LiveKitProperties properties;
    private final RoomServiceClient roomServiceClient;

    public void createRoom(Integer debateId, Integer maxParticipants, String metadata) {
        String roomName = roomName(debateId);
        execute("createRoom", roomName, () -> roomServiceClient.createRoom(
                roomName, EMPTY_TIMEOUT_SECONDS, maxParticipants, null, metadata,
                null, null, null, DEPARTURE_TIMEOUT_SECONDS).execute());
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

    public boolean updateMicState(Integer debateId, Integer userId, boolean granted, Map<String, String> attributes) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        LivekitModels.ParticipantPermission permission = micPermission(granted);
        boolean applied = executeOptional("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, permission, attributes).execute()) != null;
        if (applied) {
            log.info("LiveKit mic state updated: room={}, user={}, granted={}", roomName, identity, granted);
        }
        return applied;
    }

    public boolean updateParticipantAttributes(Integer debateId, Integer userId, Map<String, String> attributes) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        boolean applied = executeOptional("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, null, attributes).execute()) != null;
        if (applied) {
            log.info("LiveKit participant attributes updated: room={}, user={}, keys={}", roomName, identity, attributes.keySet());
        }
        return applied;
    }

    public Map<String, String> listParticipantAttributes(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        List<LivekitModels.ParticipantInfo> participants = executeOptional("listParticipants", roomName,
                () -> roomServiceClient.listParticipants(roomName).execute());
        if (participants == null) {
            return Map.of();
        }
        return participants.stream()
                .filter(participant -> identity.equals(participant.getIdentity()))
                .findFirst()
                .map(LivekitModels.ParticipantInfo::getAttributesMap)
                .orElse(Map.of());
    }

    public VoiceSpeakerSnapshot listSpeakers(Integer debateId) {
        String roomName = roomName(debateId);
        List<LivekitModels.ParticipantInfo> participants = executeOptional("listSpeakers", roomName,
                () -> roomServiceClient.listParticipants(roomName).execute());
        if (participants == null) {
            return VoiceSpeakerSnapshot.empty();
        }
        Set<String> grantedIdentities = new HashSet<>();
        int activeSpeakerCount = 0;
        for (LivekitModels.ParticipantInfo participant : participants) {
            if (!participant.getPermission().getCanPublish()) {
                continue;
            }
            if (participant.getIdentity() != null) {
                grantedIdentities.add(participant.getIdentity());
            }
            String role = participant.getAttributesMap().get(VoiceAttributesMapper.ROLE_KEY);
            if (!"CREATOR".equals(role) && !"MODERATOR".equals(role)) {
                activeSpeakerCount++;
            }
        }
        return new VoiceSpeakerSnapshot(activeSpeakerCount, grantedIdentities);
    }

    public String listPublishedAudioTrack(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        List<LivekitModels.ParticipantInfo> participants = executeOptional("listParticipants", roomName,
                () -> roomServiceClient.listParticipants(roomName).execute());
        if (participants == null) {
            return null;
        }
        return participants.stream()
                .filter(participant -> identity.equals(participant.getIdentity()))
                .flatMap(participant -> participant.getTracksList().stream())
                .filter(track -> track.getType() == LivekitModels.TrackType.AUDIO)
                .map(LivekitModels.TrackInfo::getSid)
                .findFirst()
                .orElse(null);
    }

    public void mutePublishedTrack(Integer debateId, Integer userId, String trackSid) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        boolean muted = executeOptional("mutePublishedTrack", roomName,
                () -> roomServiceClient.mutePublishedTrack(roomName, identity, trackSid, true).execute()) != null;
        if (muted) {
            log.info("LiveKit audio track muted: room={}, user={}, track={}", roomName, identity, trackSid);
        }
    }

    public void removeParticipant(Integer debateId, Integer userId) {
        String roomName = roomName(debateId);
        String identity = String.valueOf(userId);
        try {
            execute("removeParticipant", roomName, () -> roomServiceClient.removeParticipant(roomName, identity).execute());
            log.info("LiveKit participant removed: room={}, user={}", roomName, identity);
        } catch (VoiceException e) {
            log.warn("Failed to remove LiveKit participant (may have left): room={}, user={}", roomName, identity, e);
        }
    }

    private LivekitModels.ParticipantPermission micPermission(boolean granted) {
        return LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(granted)
                .setCanSubscribe(true)
                .build();
    }

    private <T> T execute(String operation, String roomName, Callable<Response<T>> call) {
        try {
            Response<T> response = call.call();
            if (!response.isSuccessful()) {
                log.error("LiveKit {} failed with HTTP status {}: room={}", operation, response.code(), roomName);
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

    private <T> T executeOptional(String operation, String roomName, Callable<Response<T>> call) {
        try {
            Response<T> response = call.call();
            if (response.isSuccessful()) {
                return response.body();
            }
            if (response.code() == HttpURLConnection.HTTP_NOT_FOUND) {
                log.debug("LiveKit {} returned 404, treated as no-op: room={}", operation, roomName);
                return null;
            }
            log.error("LiveKit {} failed with HTTP status {}: room={}", operation, response.code(), roomName);
            throw new VoiceException(BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE);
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
