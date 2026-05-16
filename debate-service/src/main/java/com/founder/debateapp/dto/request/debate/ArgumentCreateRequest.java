package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArgumentCreateRequest(
    @NotBlank @Size(max = 5000) String content,
    String replyTo
) {}
