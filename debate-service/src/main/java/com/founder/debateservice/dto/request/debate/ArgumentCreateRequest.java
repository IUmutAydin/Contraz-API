package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArgumentCreateRequest(
    @NotBlank @Size(max = 300) @Schema(description = "Content of the argument", example = "Studies show that AI tutoring improves student outcomes by 30% in controlled environments.", maxLength = 300) String content,
    @Schema(description = "UUID of the argument being replied to, if any", example = "550e8400-e29b-41d4-a716-446655440000", nullable = true) String replyTo
) {}
