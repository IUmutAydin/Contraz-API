package com.founder.userservice.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfileResponse(
        @Schema(description = "Owner user identifier", example = "1")
        Integer userId,
        @Schema(description = "User biography", example = "Full-stack developer passionate about microservices")
        String bio,
        @Schema(description = "Education information", example = "BSc Computer Science — MIT")
        String education,
        @Schema(description = "Profile picture file identifier", example = "42")
        String profilePictureId,
        @Schema(description = "Geographic location", example = "Istanbul, Turkey")
        String location
) {}
