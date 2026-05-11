package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebatePatchRequest(
    @Valid Settings settings
) {
    public record Settings(
        @Size(max = 500) String title,
        String description,
        DebateFormat format,
        DebateVisibility visibility,
        @Size(max = 5) String language,
        Integer maxParticipants,
        Instant scheduledAt,
        Integer durationMinutes,
        String rules,
        List<String> tags
    ) {}
}
