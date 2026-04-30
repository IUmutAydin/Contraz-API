package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ParticipantResponse(
    Integer id,
    Integer userId,
    String firstName,
    String lastName,
    String userName,
    String side,
    String role,
    String status,
    Instant createdAt
) {}
