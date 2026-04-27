package com.founder.debateapp.dto.request.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UserPatchRequest(
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        String firstName,

        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        String lastName,

        @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
        String userName,

        @Email(message = "Invalid email format")
        String email,

        LocalDate birthDate
) {}
