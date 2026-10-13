package com.founder.userservice.dto.response.user;

import io.swagger.v3.oas.annotations.media.Schema;
import com.founder.userservice.entity.user.AccountStatus;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record UserResponse(
        @Schema(description = "Unique user identifier", example = "1")
        Integer id,
        @Schema(description = "User's first name", example = "John")
        String firstName,
        @Schema(description = "User's last name", example = "Doe")
        String lastName,
        @Schema(description = "User's email address", example = "john.doe@example.com")
        String email,
        @Schema(description = "Unique username", example = "john_doe42")
        String userName,
        @Schema(description = "Whether the account is activated", example = "true")
        boolean enabled,
        @Schema(description = "Current account lifecycle status", example = "ACTIVE")
        AccountStatus accountStatus,
        @Schema(description = "User's date of birth", example = "1995-06-15")
        LocalDate birthDate,
        @Schema(description = "Available login methods for the account", example = "[\"GOOGLE\"]")
        List<LoginMethod> loginMethods
) {}
