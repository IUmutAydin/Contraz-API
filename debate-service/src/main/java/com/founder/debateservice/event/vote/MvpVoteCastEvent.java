package com.founder.debateservice.event.vote;

public record MvpVoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        Integer candidateId,
        Integer previousCandidateId
) {}
