package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record ReactionResponse(
    @Schema(description = "UUID of the argument this reaction belongs to", example = "550e8400-e29b-41d4-a716-446655440000") String argumentId,
    @Schema(description = "User who reacted") UserInfo user,
    @Schema(description = "Type of the reaction", example = "LIKE") String type,
    @Schema(description = "Timestamp when the reaction was created", example = "2026-07-01T18:30:00Z") Instant createdAt
) {
    public record UserInfo(
        @Schema(description = "User ID", example = "5") Integer userId,
        @Schema(description = "First name of the user", example = "Jane") String firstName,
        @Schema(description = "Last name of the user", example = "Smith") String lastName,
        @Schema(description = "Username of the user", example = "jane_smith") String userName,
        @Schema(description = "Profile picture URL", example = "https://media.contraz.app/3/abc.jpg") String profilePictureId
    ) {}
}
