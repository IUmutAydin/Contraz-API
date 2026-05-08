package com.founder.debateapp.event.sync;

public record ParticipantModeratorRemovedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String role
) {}
