package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;

public record ChatMessageRequest(
    @NotBlank String content,
    String replyTo
) {}
