package com.founder.debateapp.dto.request.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailChangeConfirmRequest(
        @NotBlank(message = "Verification code cannot be empty")
        String code,

        @NotBlank(message = "New email cannot be empty")
        @Email(message = "Invalid email format")
        String newEmail
) {}
