package com.founder.userservice.dto.request.authentication;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @Schema(description = "Email address of the account to reset password for", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254)
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email
) {}
