package com.founder.debateapp.dto.response.debate;

import java.time.Instant;

public record ReactionResponse(
    String argumentId,
    Integer userId,
    String firstName,
    String lastName,
    String userName,
    String type,
    Instant createdAt
) {}
