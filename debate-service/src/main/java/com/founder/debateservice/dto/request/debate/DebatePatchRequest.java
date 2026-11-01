package com.founder.debateservice.dto.request.debate;

import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebatePatchRequest(
    @Valid @Schema(description = "Partial debate settings — only provided fields will be updated") Settings settings
) {
    public record Settings(
        @Size(max = 80) @Schema(description = "Title of the debate", example = "Should AI Replace Human Teachers?", maxLength = 80, nullable = true) String title,
        @Size(max = 120) @Schema(description = "Debate description", example = "Exploring the pros and cons of AI-driven education", maxLength = 120, nullable = true) String description,
        @Schema(description = "Debate format", example = "ONE_VS_ONE", nullable = true) DebateFormat format,
        @Schema(description = "Visibility level of the debate", example = "PUBLIC", nullable = true) DebateVisibility visibility,
        @Size(min = 2, max = 5) @Pattern(regexp = "^[a-z]{2}$", message = "Language must be a valid ISO 639-1 code") @Schema(description = "ISO 639-1 language code", example = "en", maxLength = 5, nullable = true) String language,
        @Min(2) @Max(200) @Schema(description = "Maximum number of participants allowed", example = "200", nullable = true) Integer maxParticipants,
        @Min(2) @Max(20) @Schema(description = "Maximum number of debaters (FOR + AGAINST) allowed; omitted keeps the current value", example = "20", nullable = true) Integer maxDebaters,
        @Future @Schema(description = "Scheduled start time (ISO-8601 instant)", example = "2099-07-01T18:00:00Z", nullable = true) Instant scheduledAt,
        @Positive @Min(1) @Schema(description = "Debate duration in minutes", example = "60", nullable = true) Integer durationMinutes,
        @Size(max = 300) @Schema(description = "Custom rules for the debate", example = "No personal attacks; cite sources for claims", maxLength = 300, nullable = true) String rules,
        @Size(max = 10) @Schema(description = "Tags for categorizing the debate", example = "[\"education\",\"technology\"]", nullable = true) List<@NotBlank @Size(max = 100) String> tags,
        @Schema(description = "Existing local club id; cannot be changed after debate creation", example = "12", nullable = true) Integer clubId
    ) {
        public Settings(String title, String description, DebateFormat format, DebateVisibility visibility,
                        String language, Integer maxParticipants, Instant scheduledAt, Integer durationMinutes,
                        String rules, List<String> tags) {
            this(title, description, format, visibility, language, maxParticipants, null, scheduledAt,
                    durationMinutes, rules, tags, null);
        }
    }
}
