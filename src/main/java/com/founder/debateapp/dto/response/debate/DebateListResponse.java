package com.founder.debateapp.dto.response.debate;

import java.time.Instant;
import java.util.List;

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
    long participantCount
) {}
