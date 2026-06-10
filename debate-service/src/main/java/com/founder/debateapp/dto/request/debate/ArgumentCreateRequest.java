package com.founder.debateapp.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArgumentCreateRequest(
    @NotBlank @Size(max = 5000) @Schema(description = "Content of the argument", example = "Studies show that AI tutoring improves student outcomes by 30% in controlled environments.", maxLength = 5000) String content,
    @Schema(description = "ID of the argument being replied to, if any", example = "arg-xyz789", nullable = true) String replyTo
) {}
