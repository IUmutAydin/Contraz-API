package com.founder.debateapp.dto.request.auth;

import jakarta.validation.constraints.*;
import lombok.NonNull;

import java.time.LocalDate;

public record RegistrationRequest(
        @NotBlank(message = "First name cannot be empty")
        @NotEmpty(message = "First name cannot be empty")
        @NonNull
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        String firstName,

        @NotBlank(message = "Last name cannot be empty")
        @NotEmpty(message = "Last name cannot be empty")
        @NonNull
        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        String lastName,

        @NotBlank(message = "Username cannot be empty")
        @NotEmpty(message = "Username cannot be empty")
        @NonNull
        @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
        String userName,

        @NotBlank(message = "Email cannot be empty")
        @NotEmpty(message = "Email cannot be empty")
        @NonNull
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password cannot be empty")
        @NotEmpty(message = "Password cannot be empty")
        @NonNull
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String password,

        @Past(message = "Birth date must be in the past")
        LocalDate birthDate
) {}
