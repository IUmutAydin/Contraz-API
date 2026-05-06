package com.founder.userservice.dto.response;

import lombok.Builder;

import java.time.LocalDate;

@Builder
public record UserResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String userName,
        boolean enabled,
        LocalDate birthDate
) {}
