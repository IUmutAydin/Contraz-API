package com.founder.debateapp.service.livekit;

import com.founder.debateapp.exception.error.debate.LiveKitApiException;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import retrofit2.Call;
import retrofit2.Response;

@Slf4j
@Component
@RequiredArgsConstructor
public class LiveKitCallHelper {

    private final RoomServiceClient roomServiceClient;

    public void createRoom(String roomName) {
        execute("createRoom", roomName, () -> roomServiceClient.createRoom(roomName));
        log.info("LiveKit room created: {}", roomName);
    }

    public void deleteRoom(String roomName) {
        try {
            execute("deleteRoom", roomName, () -> roomServiceClient.deleteRoom(roomName));
            log.info("LiveKit room deleted: {}", roomName);
        } catch (LiveKitApiException e) {
            log.warn("Failed to delete LiveKit room (may be closed): {}", roomName, e);
        }
    }

    public void updateMicPermission(String roomName, String identity, boolean canPublish) {
        LivekitModels.ParticipantPermission permission = LivekitModels.ParticipantPermission.newBuilder()
                .setCanPublish(canPublish)
                .setCanSubscribe(true)
                .build();
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, null, permission));
        log.info("LiveKit mic permission updated: room={}, user={}, canPublish={}", roomName, identity, canPublish);
    }

    public void updateParticipantMetadata(String roomName, String identity, String metadata) {
        execute("updateParticipant", roomName,
                () -> roomServiceClient.updateParticipant(roomName, identity, null, metadata));
        log.info("LiveKit metadata updated: room={}, user={}", roomName, identity);
    }

    public void mutePublishedTracks(String roomName, String identity, boolean muted) {
        Response<LivekitModels.ParticipantInfo> resp = executeWithResponse("getParticipant", roomName,
                () -> roomServiceClient.getParticipant(roomName, identity));
        LivekitModels.ParticipantInfo participant = resp.body();
        if (participant == null) {
            log.warn("LiveKit participant not found: room={}, user={}", roomName, identity);
            return;
        }
        for (LivekitModels.TrackInfo track : participant.getTracksList()) {
            execute("mutePublishedTrack", roomName,
                    () -> roomServiceClient.mutePublishedTrack(roomName, identity, track.getSid(), muted));
        }
        log.info("LiveKit tracks muted: room={}, user={}, muted={}", roomName, identity, muted);
    }

    private void execute(String operation, String roomName, CallSupplier callSupplier) {
        try {
            Response<?> response = callSupplier.get().execute();
            if (!response.isSuccessful()) {
                throw new LiveKitApiException(operation + " failed: HTTP " + response.code());
            }
        } catch (LiveKitApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("LiveKit {} failed: room={}", operation, roomName, e);
            throw new LiveKitApiException(operation + " failed", e);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> Response<T> executeWithResponse(String operation, String roomName, CallSupplier callSupplier) {
        try {
            Response<?> raw = callSupplier.get().execute();
            if (!raw.isSuccessful()) {
                throw new LiveKitApiException(operation + " failed: HTTP " + raw.code());
            }
            return (Response<T>) raw;
        } catch (LiveKitApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("LiveKit {} failed: room={}", operation, roomName, e);
            throw new LiveKitApiException(operation + " failed", e);
        }
    }

    @FunctionalInterface
    private interface CallSupplier {
        Call<?> get() throws Exception;
    }
}
