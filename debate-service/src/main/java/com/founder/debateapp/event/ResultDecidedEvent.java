package com.founder.debateapp.event;

public record ResultDecidedEvent(
        Integer debateId,
        String winningSide,
        String resultType,
        int totalVotesCast,
        int forVotes,
        int againstVotes
) {}
