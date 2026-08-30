package com.founder.userservice.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record EmailChangeConfirmRequest(
        @Schema(description = "Verification token sent to the new email address", example = "483921", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Token is required")
        String token,
        @Schema(description = "The new email address being confirmed", example = "john.new@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "New email is required")
        @Email(message = "New email is not valid")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "New email is not valid")
        String newEmail
) {}
