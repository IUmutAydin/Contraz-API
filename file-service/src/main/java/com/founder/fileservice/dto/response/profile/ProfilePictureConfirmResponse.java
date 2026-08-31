package com.founder.fileservice.dto.response.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ProfilePictureConfirmResponse(
        @Schema(description = "Public CDN URL of the confirmed profile picture with cache-busting version (permanent, no expiry)", example = "https://media.contraz.app/users/3/profile-picture?v=2026-08-31T10:30:00Z") String profilePictureUrl
) {}
