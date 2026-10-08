package com.founder.debateservice.websocket.dto;

import lombok.Builder;

import java.util.Map;

@Builder
public record ReactionSnapshot(
        String argumentId,
        Map<String, Integer> reactionCounts,
        String userReaction
) {}
