package com.founder.userservice.dto.request.authentication;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequest(
        @Schema(description = "Opaque refresh token (UUID) previously obtained from login or refresh", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
        @NotBlank(message = "Refresh token is required")
        @Size(max = 36, message = "Refresh token must be at most 36 characters")
        String refreshToken
) {}
