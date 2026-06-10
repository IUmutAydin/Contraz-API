package com.founder.debateapp.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
    @NotBlank @Size(max = 2000) @Schema(description = "Content of the chat message", example = "I think the opposing side makes a valid point, but...", maxLength = 2000) String content,
    @Schema(description = "ID of the message being replied to, if any", example = "msg-abc123", nullable = true) String replyTo
) {}
