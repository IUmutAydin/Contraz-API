package com.founder.userservice.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeConfirmRequest(
        @Schema(description = "Verification token sent for password change confirmation", example = "483921", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 6, maxLength = 6)
        @NotBlank(message = "Token is required")
        @Size(min = 6, max = 6, message = "Token must be 6 digits")
        @Pattern(regexp = "^\\d{6}$", message = "Token must be 6 digits")
        String token,
        @Schema(description = "New password — min 8 chars, at least one uppercase, one lowercase, one digit, one special character", example = "NewStr0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 8, maxLength = 16)
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 16, message = "New password must be between 8 and 16 characters")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]).+$",
                message = "Password must contain at least one uppercase letter, one lowercase letter, one digit and one special character")
        String newPassword
) {}
