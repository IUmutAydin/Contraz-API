package com.founder.debateapp.event.vote;

public record MvpVoteCastEvent(
        Integer voteId,
        Integer debateId,
        Integer voterId,
        Integer candidateId,
        Integer previousCandidateId
) {}
