package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebateUpdateRequest(
    @NotNull @Valid Settings settings
) {
    public record Settings(
        @NotBlank @Size(max = 500) String title,
        String description,
        @NotNull DebateFormat format,
        @NotNull DebateVisibility visibility,
        @Size(max = 5) String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<@NotBlank String> tags
    ) {}
}
