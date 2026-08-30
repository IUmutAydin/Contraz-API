package com.founder.userservice.dto.request.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        @NotBlank(message = "Password is required")
        @Size(max = 16, message = "Password must be at most 16 characters")
        String password
) {}
