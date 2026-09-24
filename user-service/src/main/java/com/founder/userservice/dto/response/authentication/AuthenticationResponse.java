package com.founder.userservice.dto.response.authentication;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record AuthenticationResponse(
        @Schema(description = "JWT access token used for authenticated API requests", example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJqb2huLmRvZUBleGFtcGxlLmNvbSIsImlhdCI6MTcwMDAwMDAwMCwiZXhwIjoxNzAwMDAwMDYwfQ.abc123")
        String token,
        @Schema(description = "Opaque refresh token (UUID) used to obtain a new access token", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
        String refreshToken,
        @Schema(description = "Global roles of the authenticated user", example = "[\"USER\", \"MODERATOR\"]")
        List<String> roles
) {}
