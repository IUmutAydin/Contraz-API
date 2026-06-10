package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.document.debate.ReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(
    @NotNull @Schema(description = "Type of reaction to add or update", example = "LIKE") ReactionType type
) {}
