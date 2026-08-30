package com.founder.debateapp.event.vote;

public record VoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        String side,
        String previousSide
) {}
