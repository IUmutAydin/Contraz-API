package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArgumentUpdateRequest(
    @NotBlank @Size(max = 200) @Schema(description = "Updated content of the argument", example = "Recent meta-analyses show AI tutoring improves student outcomes by 35%.", maxLength = 200) String content
) {}
