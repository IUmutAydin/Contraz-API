package com.founder.debateapp.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record AuthenticationRequest(
        @Email(message = "Invalid email format")
        @NotEmpty(message = "Email cannot be empty")
        @NotBlank(message = "Email cannot be blank")
        @NotNull(message = "Email cannot be null")
        String email,
        @NotEmpty(message = "Password cannot be empty")
        @NotBlank(message = "Password cannot be blank")
        @NotNull(message = "Password cannot be null")
        String password
        
) {
}
