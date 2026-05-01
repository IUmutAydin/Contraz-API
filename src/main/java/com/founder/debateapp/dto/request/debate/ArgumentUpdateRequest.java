package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;

public record ArgumentUpdateRequest(
    @NotBlank String content,
    String mediaUrl
) {}
