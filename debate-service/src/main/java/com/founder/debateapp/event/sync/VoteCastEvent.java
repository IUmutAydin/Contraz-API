package com.founder.debateapp.event.sync;

public record VoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        String side,
        String previousSide
) {}
