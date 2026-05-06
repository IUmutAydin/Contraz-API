package com.founder.debateapp.dto.response.debate;

import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record DebateListResponse(
    Integer debateId,
    String title,
    String topic,
    String status,
    String format,
    String visibility,
    List<String> tags,
    String creatorFirstName,
    String creatorLastName,
    String creatorUserName,
    Instant scheduledAt,
    Instant startedAt,
    Integer durationMinutes,
    Instant createdAt,
    Integer participantCount
) {}
