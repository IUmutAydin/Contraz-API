package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ReplyPreviewResponse(
        @Schema(description = "UUID of the replied content") String id,
        @Schema(description = "Author of the replied content") UserInfo user,
        @Schema(description = "Side of the replied argument, null for chat messages") String side,
        @Schema(description = "Content of the replied item; omitted when the item is deleted") String content,
        @Schema(description = "Timestamp when the replied item was created") Instant createdAt,
        @Schema(description = "Timestamp when the replied item was last edited") Instant updatedAt,
        @Schema(description = "Whether the replied item has been deleted") boolean deleted
) {
    public record UserInfo(
            @Schema(description = "User ID", example = "5") Integer userId,
            @Schema(description = "First name", example = "Jane") String firstName,
            @Schema(description = "Last name", example = "Smith") String lastName,
            @Schema(description = "Username", example = "jane_smith") String userName,
            @Schema(description = "Profile picture ID") String profilePictureId
    ) {}
}
