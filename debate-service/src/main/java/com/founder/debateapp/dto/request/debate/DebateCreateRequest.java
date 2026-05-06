package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record DebateCreateRequest(
    @NotBlank @Size(max = 500) String title,
    @NotBlank String topic,
    String description,
    @NotNull DebateFormat format,
    DebateVisibility visibility,
    @Size(max = 5) String language,
    Integer maxParticipants,
    Instant scheduledAt,
    Integer durationMinutes,
    String coverImageUrl,
    String rules,
    List<@NotBlank String> tags,
    Integer minUpvotesToWin
) {
    public DebateCreateRequest {
        if (visibility == null) visibility = DebateVisibility.PUBLIC;
        if (language == null) language = "tr";
        if (maxParticipants == null) maxParticipants = 2;
    }
}
