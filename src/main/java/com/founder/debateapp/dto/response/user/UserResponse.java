package com.founder.debateapp.dto.response.user;

import java.time.Instant;
import java.time.LocalDate;

public record UserResponse(
        String firstName,
        String lastName,
        String userName,
        String email,
        LocalDate birthDate,
        boolean enabled,
        Instant createdAt
) {}
