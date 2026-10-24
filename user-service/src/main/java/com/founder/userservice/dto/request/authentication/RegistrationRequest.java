package com.founder.userservice.dto.request.authentication;

import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegistrationRequest(
        @Schema(description = "User's first name", example = "John", minLength = 2, maxLength = 50)
        @NotBlank(message = "First name is required")
        @Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
        String firstName,
        @Schema(description = "User's last name", example = "Doe", minLength = 2, maxLength = 50)
        @NotBlank(message = "Last name is required")
        @Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
        String lastName,
        @Schema(description = "Unique username — letters, numbers, and underscores only", example = "john_doe42", minLength = 3, maxLength = 30)
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 30, message = "Username must be between 3 and 30 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username can only contain letters, numbers and underscores")
        String userName,
        @Schema(description = "Date of birth — must be a past date", example = "1995-06-15")
        @NotNull(message = "Birth date is required")
        @Past(message = "Birth date must be in the past")
        LocalDate birthDate,
        @Schema(description = "Email address", example = "john.doe@example.com", maxLength = 254)
        @NotBlank(message = "Email is required")
        @Email(message = "Email is not valid")
        @Size(max = 254, message = "Email must be at most 254 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Email is not valid")
        String email,
        @Schema(description = "Password — min 8 chars, at least one uppercase, one lowercase, one digit, one special character", example = "Str0ng!Pass", minLength = 8, maxLength = 16)
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 16, message = "Password must be between 8 and 16 characters")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]).+$",
                message = "Password must contain at least one uppercase letter, one lowercase letter, one digit and one special character")
        String password,
        @Schema(description = "Current Terms of Service and Community Guidelines accepted by the user")
        @Valid LegalAcceptanceRequest legalAcceptance
) {
    public RegistrationRequest(
            String firstName,
            String lastName,
            String userName,
            LocalDate birthDate,
            String email,
            String password) {
        this(firstName, lastName, userName, birthDate, email, password, null);
    }
}
