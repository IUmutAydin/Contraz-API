package com.founder.userservice.dto.request;

import jakarta.validation.constraints.NotBlank;

public record PasswordChangeConfirmRequest(
        @NotBlank(message = "Token is required")
        String token
) {}
