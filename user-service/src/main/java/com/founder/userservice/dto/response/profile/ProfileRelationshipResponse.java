package com.founder.userservice.dto.response.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfileRelationshipResponse(
        @Schema(description = "Whether the requested profile belongs to the requester")
        boolean self,
        @Schema(description = "Whether the requester follows the requested user")
        boolean following,
        @Schema(description = "Whether the requested user follows the requester")
        boolean followedBy,
        @Schema(description = "Whether the requester blocks the requested user")
        boolean blocking,
        @Schema(description = "Whether the requested user blocks the requester")
        boolean blockedBy
) {}
