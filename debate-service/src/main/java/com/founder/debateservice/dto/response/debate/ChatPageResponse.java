package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record ChatPageResponse(
    @Schema(description = "List of chat messages in the current page") List<ChatMessageResponse> messages,
    @Schema(description = "Whether older messages exist beyond this page", example = "true") boolean hasOlder,
    @Schema(description = "Whether newer messages exist beyond this page", example = "false") boolean hasNewer
) {}
