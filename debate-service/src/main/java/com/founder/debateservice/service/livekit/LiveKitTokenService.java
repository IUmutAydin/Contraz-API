package com.founder.debateservice.service.livekit;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.redis.UserProfileCacheService;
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
    private final UserProfileCacheService userProfileCacheService;
    private final VoiceAttributesMapper attributesMapper;

    public VoiceTokenResponse generateToken(Integer userId, Integer debateId,
                                            String participantRole, String participantSide,
                                            String participantStatus) {
        String roomName = properties.getRoomPrefix() + debateId;
        boolean roomAdmin = "CREATOR".equals(participantRole);
        boolean canPublish = "CREATOR".equals(participantRole) || "MODERATOR".equals(participantRole);
        boolean canSubscribe = true;

        AccessToken token = new AccessToken(properties.getApiKey(), properties.getApiSecret());
        token.setIdentity(String.valueOf(userId));
        token.setName(displayName(userId));
        token.setTtl(Duration.ofMinutes(properties.getTokenTtlMinutes()).toMillis());
        token.getAttributes().putAll(attributesMapper.toInitialAttributes(participantRole, participantSide, properties.getBudgetSeconds()));
        token.addGrants(
                new RoomJoin(true),
                new RoomName(roomName),
                new RoomAdmin(roomAdmin),
                new CanPublish(canPublish),
                new CanSubscribe(canSubscribe)
        );

        Instant expiresAt = Instant.now().plus(properties.getTokenTtlMinutes(), ChronoUnit.MINUTES);

        return VoiceTokenResponse.builder()
                .token(token.toJwt())
                .url(properties.getUrl())
                .roomName(roomName)
                .expiresAt(expiresAt)
                .canPublish(canPublish)
                .canSubscribe(canSubscribe)
                .build();
    }

    private String displayName(Integer userId) {
        CachedUserProfileDocument profile = userProfileCacheService.getOrLoad(userId);
        if (profile == null) {
            return String.valueOf(userId);
        }
        String name = ((profile.getFirstName() == null ? "" : profile.getFirstName())
                + " " + (profile.getLastName() == null ? "" : profile.getLastName())).trim();
        if (name.isBlank()) {
            return String.valueOf(userId);
        }
        return name;
    }
}
