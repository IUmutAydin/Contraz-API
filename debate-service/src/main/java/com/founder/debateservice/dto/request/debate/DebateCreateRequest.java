package com.founder.debateservice.dto.request.debate;

import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebateCreateRequest(
    @NotNull @Valid @Schema(description = "Debate configuration settings") Settings settings
) {
    public record Settings(
        @NotBlank @Size(max = 80) @Schema(description = "Title of the debate", example = "Should AI Replace Human Teachers?", maxLength = 80) String title,
        @Size(max = 400) @Schema(description = "Debate description", example = "Exploring the pros and cons of AI-driven education", maxLength = 400) String description,
        @NotNull @Schema(description = "Debate format", example = "ONE_VS_ONE") DebateFormat format,
        @NotNull @Schema(description = "Visibility level of the debate", example = "PUBLIC") DebateVisibility visibility,
        @NotBlank @Size(min = 2, max = 5) @Pattern(regexp = "^[a-z]{2}$", message = "Language must be a valid ISO 639-1 code") @Schema(description = "ISO 639-1 language code", example = "en") String language,
        @Min(2) @Max(200) @Schema(description = "Maximum total room participants (creator, moderators, debaters and observers); defaults to 200", example = "200", nullable = true) Integer maxParticipants,
        @Min(2) @Max(20) @Schema(description = "Maximum number of debaters (FOR + AGAINST) allowed; defaults to 20; fixed to 2 for ONE_VS_ONE", example = "20", nullable = true) Integer maxDebaters,
        @Future @Schema(description = "Scheduled start time (ISO-8601 instant)", example = "2099-07-01T18:00:00Z") Instant scheduledAt,
        @Positive @Min(1) @Max(480) @Schema(description = "Debate duration in minutes", example = "60") Integer durationMinutes,
        @Size(max = 300) @Schema(description = "Custom rules for the debate", example = "No personal attacks; cite sources for claims", maxLength = 300) String rules,
        @Size(max = 10) @Schema(description = "Tags for categorizing the debate", example = "[\"education\",\"technology\",\"AI\"]") List<@NotBlank @Size(max = 30) String> tags,
        @Schema(description = "Local club id when visibility is CLUB", example = "12", nullable = true) Integer clubId
    ) {
        public Settings {
            if (maxDebaters == null) {
                maxDebaters = 20;
            }
            if (maxParticipants == null) {
                maxParticipants = 200;
            }
        }

        public Settings(String title, String description, DebateFormat format, DebateVisibility visibility,
                        String language, Integer maxParticipants, Instant scheduledAt, Integer durationMinutes,
                        String rules, List<@NotBlank String> tags) {
            this(title, description, format, visibility, language, maxParticipants, null, scheduledAt,
                    durationMinutes, rules, tags, null);
        }
    }
}
