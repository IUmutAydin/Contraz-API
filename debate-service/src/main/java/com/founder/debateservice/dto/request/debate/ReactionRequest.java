package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ReactionRequest(
    @NotBlank @Schema(description = "Free-form Unicode emoji reaction", example = "🔥") String type
) {}
