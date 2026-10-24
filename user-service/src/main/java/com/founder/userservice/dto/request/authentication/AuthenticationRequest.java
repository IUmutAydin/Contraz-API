package com.founder.userservice.dto.request.authentication;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthenticationRequest(
        @Schema(description = "Registered email address", example = "john.doe@example.com", maxLength = 254)
        @NotBlank(message = "Email is required")
        @Email(message = "Email is not valid")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email,
        @Schema(description = "Account password", example = "Str0ng!Pass")
        @NotBlank(message = "Password is required")
        @Size(max = 16, message = "Password must be at most 16 characters")
        String password
) {}
