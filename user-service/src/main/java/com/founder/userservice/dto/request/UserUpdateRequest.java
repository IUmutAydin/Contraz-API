package com.founder.userservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UserUpdateRequest(
        @Schema(description = "User's first name", example = "John", minLength = 2, maxLength = 50)
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        String firstName,
        @Schema(description = "User's last name", example = "Doe", minLength = 2, maxLength = 50)
        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        String lastName,
        @Schema(description = "Unique username — letters, numbers, and underscores only", example = "john_doe42", minLength = 3, maxLength = 30)
        @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username can only contain letters, numbers and underscores")
        String userName,
        @Schema(description = "Date of birth — must be a past date", example = "1995-06-15")
        LocalDate birthDate,
        @Schema(description = "Email address", example = "john.doe@example.com")
        @Email(message = "Email is not valid")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Email is not valid")
        String email
) {}
