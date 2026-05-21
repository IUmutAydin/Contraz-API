package com.founder.debateapp.event;

public record VoteClosedEvent(
        Integer debateId,
        String voteStatus
) {}
