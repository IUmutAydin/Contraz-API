package com.founder.debateapp.service.sync.event;

public record ParticipantModeratorRemovedEvent(
        Integer participantId,
        Integer debateId,
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String role
) {}
