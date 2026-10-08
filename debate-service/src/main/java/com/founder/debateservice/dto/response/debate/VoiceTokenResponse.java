package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;

@Builder
public record VoiceTokenResponse(
        @Schema(description = "LiveKit JWT access token") String token,
        @Schema(description = "LiveKit server URL") String url,
        @Schema(description = "Room name (debate:{id})") String roomName,
        @Schema(description = "Token expiration timestamp") Instant expiresAt,
        @Schema(description = "Whether user can publish (mic) tracks") boolean canPublish,
        @Schema(description = "Whether user can subscribe (listen) to tracks") boolean canSubscribe
) {}
