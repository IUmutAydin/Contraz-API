package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
    @NotBlank @Size(max = 200) @Schema(description = "Content of the chat message", example = "I think the opposing side makes a valid point, but...", maxLength = 200) String content,
    @Size(max = 36) @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$", message = "Reply target must be a valid UUID") @Schema(description = "UUID of the message being replied to, if any", example = "550e8400-e29b-41d4-a716-446655440002", maxLength = 36, nullable = true) String replyTo
) {}
