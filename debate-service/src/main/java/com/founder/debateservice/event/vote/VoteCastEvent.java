package com.founder.debateservice.event.vote;

public record VoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        String side,
        String previousSide
) {}
