package com.founder.userservice.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailChangeConfirmRequest(
        @Schema(description = "Verification token sent to the new email address", example = "483921", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 6, maxLength = 6)
        @NotBlank(message = "Token is required")
        @Size(min = 6, max = 6, message = "Token must be 6 digits")
        @Pattern(regexp = "^\\d{6}$", message = "Token must be 6 digits")
        String token,
        @Schema(description = "The new email address being confirmed", example = "john.new@example.com", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254)
        @NotBlank(message = "New email is required")
        @Email(message = "New email is not valid")
        @Size(max = 254, message = "New email must be at most 254 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "New email is not valid")
        String newEmail
) {}
