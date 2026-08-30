package com.founder.userservice.dto.request.club;

import com.founder.userservice.entity.club.ClubVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClubCreateRequest(
        @NotBlank(message = "Club title is required")
        @Size(max = 120, message = "Club title must be at most 120 characters")
        String title,
        @Size(max = 2000, message = "Club description must be at most 2000 characters")
        String description,
        @Size(max = 5000, message = "Club rules must be at most 5000 characters")
        String rules,
        @NotNull(message = "Club visibility is required")
        ClubVisibility visibility
) {}
