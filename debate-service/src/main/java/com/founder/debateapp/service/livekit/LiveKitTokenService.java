package com.founder.debateapp.service.livekit;

import com.founder.debateapp.dto.response.debate.VoiceTokenResponse;
import com.founder.debateapp.properties.LiveKitProperties;
import io.livekit.server.AccessToken;
import io.livekit.server.CanPublish;
import io.livekit.server.CanSubscribe;
import io.livekit.server.RoomAdmin;
import io.livekit.server.RoomJoin;
import io.livekit.server.RoomName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class LiveKitTokenService {

    private final LiveKitProperties properties;

    public VoiceTokenResponse generateToken(Integer userId, Integer debateId,
                                            String participantRole, String participantStatus) {
        String roomName = properties.getRoomPrefix() + debateId;
        boolean canPublish = "CREATOR".equals(participantRole) || "MODERATOR".equals(participantRole);
        boolean roomAdmin = "CREATOR".equals(participantRole);
        boolean canSubscribe = "ACCEPTED".equals(participantStatus) || "CREATOR".equals(participantRole);

        AccessToken token = new AccessToken(properties.getApiKey(), properties.getApiSecret());
        token.setIdentity(String.valueOf(userId));
        token.setName(String.valueOf(userId));
        token.setTtl(Duration.ofHours(properties.getTokenTtlHours()).toMillis());
        token.addGrants(
                new RoomJoin(true),
                new RoomName(roomName),
                new RoomAdmin(roomAdmin),
                new CanPublish(canPublish),
                new CanSubscribe(canSubscribe)
        );

        Instant expiresAt = Instant.now().plus(properties.getTokenTtlHours(), ChronoUnit.HOURS);

        return VoiceTokenResponse.builder()
                .token(token.toJwt())
                .url(properties.getUrl())
                .roomName(roomName)
                .expiresAt(expiresAt)
                .canPublish(canPublish)
                .canSubscribe(canSubscribe)
                .build();
    }
}
