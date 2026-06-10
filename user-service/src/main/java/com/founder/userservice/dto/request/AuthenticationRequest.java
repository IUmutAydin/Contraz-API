package com.founder.userservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AuthenticationRequest(
        @Schema(description = "Registered email address", example = "john.doe@example.com")
        @NotBlank(message = "Email is required")
        String email,
        @Schema(description = "Account password", example = "Str0ng!Pass")
        @NotBlank(message = "Password is required")
        String password
) {}
