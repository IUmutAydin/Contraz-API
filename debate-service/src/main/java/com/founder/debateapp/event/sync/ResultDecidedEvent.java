package com.founder.debateapp.event.sync;

public record ResultDecidedEvent(
        Integer debateId,
        String winningSide,
        String resultType,
        int totalVotesCast,
        int forVotes,
        int againstVotes
) {}
