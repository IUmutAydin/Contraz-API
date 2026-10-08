package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ChatMessageResponse(
    @Schema(description = "Unique message UUID", example = "550e8400-e29b-41d4-a716-446655440002") String messageId,
    @Schema(description = "User who sent the message") UserInfo user,
    @Schema(description = "Content of the chat message", example = "I think the opposing side makes a valid point.") String content,
    @Schema(description = "Preview of the message being replied to, if any") ReplyPreviewResponse replyTo,
    @Schema(description = "Timestamp when the message was sent", example = "2026-07-01T18:25:00Z") Instant createdAt,
    @Schema(description = "Timestamp when the message was last edited", example = "2026-07-01T18:26:00Z") Instant editedAt,
    @Schema(description = "Whether the message has been soft-deleted", example = "false") boolean deleted
) {
    public record UserInfo(
        @Schema(description = "User ID", example = "5") Integer userId,
        @Schema(description = "First name of the user", example = "Jane") String firstName,
        @Schema(description = "Last name of the user", example = "Smith") String lastName,
        @Schema(description = "Username of the user", example = "jane_smith") String userName,
        @Schema(description = "Profile picture URL", example = "https://media.contraz.app/3/abc.jpg") String profilePictureId
    ) {}
}
