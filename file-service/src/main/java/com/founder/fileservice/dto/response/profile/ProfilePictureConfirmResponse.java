package com.founder.fileservice.dto.response.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfilePictureConfirmResponse(
        @Schema(description = "Public CDN URL of the confirmed profile picture (permanent, no expiry)", example = "https://media.contraz.app/3/a1b2c3d4.jpg") String profilePictureUrl
) {}
