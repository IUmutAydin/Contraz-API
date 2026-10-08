package com.founder.debateservice.dto.response.debate;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record ArgumentPageResponse(
    @Schema(description = "List of arguments in the current page") List<ArgumentResponse> arguments,
    @Schema(description = "Whether older arguments exist beyond this page", example = "true") boolean hasOlder,
    @Schema(description = "Whether newer arguments exist beyond this page", example = "false") boolean hasNewer
) {}
