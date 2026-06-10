package com.founder.debateapp.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageEditRequest(
    @NotBlank @Size(max = 2000) @Schema(description = "Updated content of the chat message", example = "I think the opposing side makes a valid point, however...", maxLength = 2000) String content
) {}
