package com.founder.debateapp.event.vote;

public record VoteClosedEvent(
        Integer debateId,
        String voteStatus
) {}
