package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;

public record ChatMessageEditRequest(
    @NotBlank String content
) {}
