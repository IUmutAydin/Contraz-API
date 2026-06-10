package com.founder.userservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @Schema(description = "Current account password for verification", example = "OldStr0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Current password is required")
        @Size(max = 128, message = "Current password must be at most 128 characters")
        String currentPassword,
        @Schema(description = "New password — min 8 chars, at least one uppercase, one lowercase, one digit, one special character", example = "NewStr0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 8, maxLength = 128)
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 128, message = "New password must be between 8 and 128 characters")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]).+$",
                message = "Password must contain at least one uppercase letter, one lowercase letter, one digit and one special character")
        String newPassword,
        @Schema(description = "Must match the new password exactly", example = "NewStr0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Password confirmation is required")
        String confirmPassword
) {}
