package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebateCreateRequest(
    @NotNull @Valid @Schema(description = "Debate configuration settings") Settings settings
) {
    public record Settings(
        @NotBlank @Size(max = 500) @Schema(description = "Title of the debate", example = "Should AI Replace Human Teachers?", maxLength = 500) String title,
        @Schema(description = "Detailed description of the debate topic", example = "Exploring the pros and cons of AI-driven education") String description,
        @NotNull @Schema(description = "Debate format", example = "OXFORD") DebateFormat format,
        @Schema(description = "Visibility level — defaults to PUBLIC if omitted", example = "PUBLIC") DebateVisibility visibility,
        @Schema(description = "ISO 639-1 language code — defaults to 'en' if omitted", example = "en") String language,
        @Schema(description = "Maximum number of participants allowed", example = "10") Integer maxParticipants,
        @Schema(description = "Scheduled start time (ISO-8601 instant)", example = "2026-07-01T18:00:00Z") Instant scheduledAt,
        @Schema(description = "Debate duration in minutes", example = "60") Integer durationMinutes,
        @Schema(description = "Custom rules for the debate", example = "No personal attacks; cite sources for claims") String rules,
        @Schema(description = "Tags for categorizing the debate", example = "[\"education\",\"technology\",\"AI\"]") List<@NotBlank String> tags
    ) {
        public Settings {
            if (visibility == null) visibility = DebateVisibility.PUBLIC;
            if (language == null) language = "en";
        }
    }
}
