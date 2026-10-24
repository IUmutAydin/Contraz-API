package com.founder.userservice.dto.request.club;

import com.founder.userservice.entity.club.ClubVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClubUpdateRequest(
        @NotBlank(message = "Club title is required")
        @Size(max = 80, message = "Club title must be at most 80 characters")
        @Schema(maxLength = 80)
        String title,
        @Size(max = 400, message = "Club description must be at most 400 characters")
        @Schema(maxLength = 400, nullable = true)
        String description,
        @Size(max = 800, message = "Club rules must be at most 800 characters")
        @Schema(maxLength = 800, nullable = true)
        String rules,
        @NotNull(message = "Club visibility is required")
        ClubVisibility visibility
) {}
