package com.founder.userservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailChangeRequest(
        @Schema(description = "Desired new email address", example = "john.new@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "New email is required")
        @Email(message = "New email is not valid")
        String newEmail,
        @Schema(description = "Current account password for verification", example = "Str0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Password is required")
        String password
) {}
