package com.founder.debateservice.dto.request.debate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record MicGrantRequest(
        @NotNull @Schema(description = "User ID to grant/revoke mic access", example = "5")
        Integer userId
) {}
