package com.founder.debateapp.dto.request.debate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record DebateCreateRequest(
        @NotBlank @Size(min = 3, max = 500) String title,
        String description,
        String topic,
        String format,
        String visibility,
        String language,
        Integer maxParticipants,
        Integer durationMinutes,
        String rules,
        List<String> tags
) {}
