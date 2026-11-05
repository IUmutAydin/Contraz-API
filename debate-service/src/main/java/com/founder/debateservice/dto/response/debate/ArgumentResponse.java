package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;
import java.util.Map;

@Builder
public record ArgumentResponse(
    @Schema(description = "Unique argument UUID", example = "550e8400-e29b-41d4-a716-446655440000") String argumentId,
    @Schema(description = "ID of the participant who submitted the argument", example = "3") Integer participantId,
    @Schema(description = "User information of the argument author") UserInfo user,
    @Schema(description = "Side the argument supports", example = "FOR") String side,
    @Schema(description = "Content of the argument", example = "Studies show that AI tutoring improves student outcomes by 30%.") String content,
    @Schema(description = "Preview of the parent argument, if any") ReplyPreviewResponse replyTo,
    @Schema(description = "Timestamp when the argument was created", example = "2026-07-01T18:15:30Z") Instant createdAt,
    @Schema(description = "Timestamp when the argument was last edited", example = "2026-07-01T18:20:00Z") Instant updatedAt,
    @Schema(description = "Reaction counts keyed by emoji", example = "{\"🔥\":12,\"👍\":2}") Map<String, Integer> reactionCounts,
    @Schema(description = "Emoji of the requesting user's own reaction for this argument", example = "🔥") String myReaction
) {
    public record UserInfo(
        @Schema(description = "User ID", example = "5") Integer userId,
        @Schema(description = "First name of the user", example = "Jane") String firstName,
        @Schema(description = "Last name of the user", example = "Smith") String lastName,
        @Schema(description = "Username of the user", example = "jane_smith") String userName,
        @Schema(description = "Profile picture URL", example = "https://media.contraz.app/3/abc.jpg") String profilePictureId
    ) {}
}
