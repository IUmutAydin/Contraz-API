package com.founder.debateapp.service.sync.event;

public record VoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        String side,
        String previousSide
) {}
