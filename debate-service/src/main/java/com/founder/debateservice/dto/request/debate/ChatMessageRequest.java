package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
    @NotBlank @Size(max = 300) @Schema(description = "Content of the chat message", example = "I think the opposing side makes a valid point, but...", maxLength = 300) String content,
    @Schema(description = "UUID of the message being replied to, if any", example = "550e8400-e29b-41d4-a716-446655440002", nullable = true) String replyTo
) {}
