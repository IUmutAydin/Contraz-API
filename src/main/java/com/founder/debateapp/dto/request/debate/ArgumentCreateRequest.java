package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;

public record ArgumentCreateRequest(
    @NotBlank String content,
    String mediaUrl
) {}
