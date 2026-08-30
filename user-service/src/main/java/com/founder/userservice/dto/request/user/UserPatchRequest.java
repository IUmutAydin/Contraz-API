package com.founder.userservice.dto.request.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UserPatchRequest(
        @Schema(description = "User's first name (nullable — omit to keep current)", example = "John", minLength = 2, maxLength = 50, nullable = true)
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        String firstName,
        @Schema(description = "User's last name (nullable — omit to keep current)", example = "Doe", minLength = 2, maxLength = 50, nullable = true)
        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        String lastName,
        @Schema(description = "Unique username — letters, numbers, and underscores only (nullable — omit to keep current)", example = "john_doe42", minLength = 3, maxLength = 30, nullable = true)
        @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username can only contain letters, numbers and underscores")
        String userName,
        @Schema(description = "Date of birth (nullable — omit to keep current)", example = "1995-06-15", nullable = true)
        @Past(message = "Birth date must be in the past")
        LocalDate birthDate
) {}
