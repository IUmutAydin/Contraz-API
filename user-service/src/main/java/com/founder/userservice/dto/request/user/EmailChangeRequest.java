package com.founder.userservice.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailChangeRequest(
        @Schema(description = "Desired new email address", example = "john.new@example.com", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254)
        @NotBlank(message = "New email is required")
        @Email(message = "New email is not valid")
        @Size(max = 254, message = "New email must be at most 254 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "New email is not valid")
        String newEmail,
        @Schema(description = "Current account password for verification", example = "Str0ng!Pass", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Password is required")
        @Size(max = 16, message = "Password must be at most 16 characters")
        String password
) {}
