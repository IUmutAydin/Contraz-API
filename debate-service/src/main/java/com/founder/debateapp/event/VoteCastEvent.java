package com.founder.debateapp.event;

public record VoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        String side,
        String previousSide
) {}
