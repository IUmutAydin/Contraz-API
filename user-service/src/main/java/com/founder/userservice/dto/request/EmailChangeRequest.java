package com.founder.userservice.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailChangeRequest(
        @NotBlank(message = "New email is required")
        @Email(message = "New email is not valid")
        String newEmail,
        @NotBlank(message = "Password is required")
        String password
) {}
