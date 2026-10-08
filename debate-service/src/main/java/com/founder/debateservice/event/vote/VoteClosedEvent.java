package com.founder.debateservice.event.vote;

public record VoteClosedEvent(
        Integer debateId,
        String voteStatus
) {}
