package com.founder.debateservice.websocket.dto;

import lombok.Builder;

import java.time.Instant;

@Builder
public record WsVotePayload(
        Integer debateId,
        String voteStatus,
        Instant voteEndsAt
) {}
