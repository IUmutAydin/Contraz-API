package com.founder.debateapp.event;

public record VoteOpenedEvent(
        Integer debateId,
        String voteStatus
) {}
