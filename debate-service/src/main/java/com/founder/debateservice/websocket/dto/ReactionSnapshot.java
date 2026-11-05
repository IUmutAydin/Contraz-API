package com.founder.debateservice.websocket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.Map;

@Builder
public record ReactionSnapshot(
        @Schema(description = "UUID of the argument the reaction belongs to") String argumentId,
        @Schema(description = "All reaction emoji counts for the argument", example = "{\"🔥\": 12}") Map<String, Integer> reactionCounts,
        @Schema(description = "ID of the user who performed this reaction") Integer actorUserId,
        @Schema(description = "Emoji the actor reacted with (null on delete)", example = "🔥") String actorEmoji
) {}
